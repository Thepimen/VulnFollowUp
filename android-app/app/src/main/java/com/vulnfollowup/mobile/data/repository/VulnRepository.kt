package com.vulnfollowup.mobile.data.repository

import com.google.gson.Gson
import com.vulnfollowup.mobile.data.local.SessionStorage
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.local.VulnerabilityDao
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.remote.ApiErrorDto
import com.vulnfollowup.mobile.data.remote.LoginRequestDto
import com.vulnfollowup.mobile.data.remote.StatusTransitionRequestDto
import com.vulnfollowup.mobile.data.remote.VulnFollowUpApi
import com.vulnfollowup.mobile.data.remote.VulnerabilityDetailDto
import com.vulnfollowup.mobile.data.remote.VulnerabilitySummaryDto
import retrofit2.HttpException
import java.io.IOException

data class VulnerabilitySyncResult(
    val items: List<VulnerabilityEntity>,
    val isOfflineMode: Boolean,
    val statusNotice: String? = null
)

data class VulnerabilityDetailResult(
    val detail: VulnerabilityDetailDto,
    val isOfflineMode: Boolean
)

/**
 * Single Source of Truth repository implementing Network-First with SQLite Room
 * Offline Cache Fallback for field incident analysts.
 */
class VulnRepository(
    private val api: VulnFollowUpApi,
    private val dao: VulnerabilityDao,
    private val sessionManager: SessionStorage
) {
    private val gson = Gson()

    suspend fun login(username: String, password: String): Result<UserSession> {
        return try {
            val res = api.login(LoginRequestDto(username = username.trim(), password = password))
            val session = UserSession(
                accessToken = res.accessToken,
                userId = res.user?.id ?: res.userId,
                username = res.user?.username ?: res.username,
                fullName = res.user?.fullName ?: res.username,
                role = res.user?.role ?: res.role
            )
            sessionManager.saveSession(session)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(Exception(parseFriendlyError(e)))
        }
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    suspend fun loadVulnerabilities(
        severity: String?,
        status: String?,
        search: String?
    ): Result<VulnerabilitySyncResult> {
        val cleanSeverity = severity?.takeIf { it.isNotBlank() }
        val cleanStatus = status?.takeIf { it.isNotBlank() }
        val cleanSearch = search?.trim()?.takeIf { it.isNotBlank() }

        return try {
            val remotePage = api.getVulnerabilities(
                severity = cleanSeverity,
                status = cleanStatus,
                search = cleanSearch,
                page = 0,
                size = 50,
                sort = "cvssScore,desc"
            )
            val now = System.currentTimeMillis()
            val mapped = remotePage.content.map { dto ->
                val existing = dao.getById(dto.id)
                dto.toEntity(
                    cachedDescription = existing?.description,
                    cachedRemediation = existing?.remediationPlan,
                    syncedAt = now
                )
            }
            dao.upsertAll(mapped)
            Result.success(
                VulnerabilitySyncResult(
                    items = mapped,
                    isOfflineMode = false
                )
            )
        } catch (e: Exception) {
            if (e is HttpException && e.code() == 401) {
                return Result.failure(Exception("Sesión expirada (401). Vuelve a iniciar sesión."))
            }
            val cached = dao.queryCached(
                severity = cleanSeverity,
                status = cleanStatus,
                search = cleanSearch
            )
            if (cached.isNotEmpty()) {
                Result.success(
                    VulnerabilitySyncResult(
                        items = cached,
                        isOfflineMode = true,
                        statusNotice = parseFriendlyError(e)
                    )
                )
            } else {
                Result.failure(Exception(parseFriendlyError(e)))
            }
        }
    }

    suspend fun loadVulnerabilityDetail(id: Int): Result<VulnerabilityDetailResult> {
        return try {
            val remote = api.getVulnerabilityById(id)
            dao.upsertOne(remote.toEntity(System.currentTimeMillis()))
            Result.success(VulnerabilityDetailResult(detail = remote, isOfflineMode = false))
        } catch (e: Exception) {
            val cached = dao.getById(id)
            if (cached != null) {
                Result.success(
                    VulnerabilityDetailResult(
                        detail = cached.toFallbackDetailDto(),
                        isOfflineMode = true
                    )
                )
            } else {
                Result.failure(Exception(parseFriendlyError(e)))
            }
        }
    }

    suspend fun transitionStatus(
        id: Int,
        newStatus: String,
        justification: String,
        commentText: String? = null,
        evidenceUrl: String? = null
    ): Result<VulnerabilityDetailDto> {
        return try {
            val updated = api.updateVulnerabilityStatus(
                id = id,
                request = StatusTransitionRequestDto(
                    newStatus = newStatus,
                    justification = justification.trim(),
                    commentText = commentText?.trim()?.takeIf { it.isNotEmpty() },
                    evidenceUrl = evidenceUrl?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
            dao.upsertOne(updated.toEntity(System.currentTimeMillis()))
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception(parseFriendlyError(e)))
        }
    }

    private fun parseFriendlyError(error: Throwable): String {
        return when (error) {
            is HttpException -> {
                val rawBody = try {
                    error.response()?.errorBody()?.string()
                } catch (_: Exception) {
                    null
                }
                val parsedMsg = try {
                    rawBody?.let { gson.fromJson(it, ApiErrorDto::class.java)?.message }
                } catch (_: Exception) {
                    null
                }
                when (error.code()) {
                    401 -> parsedMsg ?: "Credenciales inválidas o sesión JWT expirada (401)."
                    403 -> parsedMsg ?: "Tu rol actual no tiene permisos para esta operación (403)."
                    else -> parsedMsg ?: "Error HTTP ${error.code()} del servidor."
                }
            }
            is IOException -> "Sin conexión HTTPS con el servidor. Verifica que Spring Boot esté activo en el puerto 8443."
            else -> error.message ?: "Error inesperado en la comunicación con la API."
        }
    }
}

private fun VulnerabilitySummaryDto.toEntity(
    cachedDescription: String?,
    cachedRemediation: String?,
    syncedAt: Long
): VulnerabilityEntity = VulnerabilityEntity(
    id = id,
    internalCode = internalCode,
    cveId = cveId,
    title = title,
    description = cachedDescription,
    status = status,
    cvssVersion = cvssVersion,
    cvssVector = cvssVector,
    cvssScore = cvssScore,
    severity = severity,
    remediationPlan = cachedRemediation,
    assignedUsername = assignedUsername,
    discoveredAt = discoveredAt,
    targetRemediationDate = targetRemediationDate,
    affectedAssetsCount = affectedAssetsCount,
    primaryProviderName = primaryProviderName,
    lastSyncedAt = syncedAt
)

private fun VulnerabilityDetailDto.toEntity(syncedAt: Long): VulnerabilityEntity =
    VulnerabilityEntity(
        id = id,
        internalCode = internalCode,
        cveId = cveId,
        title = title,
        description = description,
        status = status,
        cvssVersion = cvssVersion,
        cvssVector = cvssVector,
        cvssScore = cvssScore,
        severity = severity,
        remediationPlan = remediationPlan,
        assignedUsername = assignedUsername,
        discoveredAt = discoveredAt,
        targetRemediationDate = targetRemediationDate,
        affectedAssetsCount = affectedAssetsCount,
        primaryProviderName = primaryProviderName,
        lastSyncedAt = syncedAt
    )

private fun VulnerabilityEntity.toFallbackDetailDto(): VulnerabilityDetailDto =
    VulnerabilityDetailDto(
        id = id,
        internalCode = internalCode,
        cveId = cveId,
        title = title,
        description = description
            ?: "Detalle completo pendiente de sincronización online (mostrando registro local de Room).",
        status = status,
        cvssVersion = cvssVersion,
        cvssVector = cvssVector,
        cvssScore = cvssScore,
        severity = severity,
        remediationPlan = remediationPlan,
        assignedUsername = assignedUsername,
        discoveredAt = discoveredAt,
        targetRemediationDate = targetRemediationDate,
        resolvedAt = null,
        affectedAssetsCount = affectedAssetsCount,
        primaryProviderName = primaryProviderName,
        affectedAssets = emptyList(),
        comments = emptyList(),
        auditTrail = emptyList()
    )
