package com.vulnfollowup.mobile.data.repository

import com.google.gson.Gson
import com.vulnfollowup.mobile.data.local.SessionManager
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.local.VulnerabilityDao
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.remote.AiChatRequestDto
import com.vulnfollowup.mobile.data.remote.AiChatResponseDto
import com.vulnfollowup.mobile.data.remote.AiChatTurnDto
import com.vulnfollowup.mobile.data.remote.ApiErrorDto
import com.vulnfollowup.mobile.data.remote.LoginRequestDto
import com.vulnfollowup.mobile.data.remote.StatusTransitionRequestDto
import com.vulnfollowup.mobile.data.remote.VulnFollowUpApi
import com.vulnfollowup.mobile.data.remote.VulnerabilityDetailDto
import com.vulnfollowup.mobile.data.remote.VulnerabilitySummaryDto
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale

data class VulnerabilitySyncResult(
    val items: List<VulnerabilityEntity>,
    val isOfflineMode: Boolean,
    val statusNotice: String? = null
)

data class VulnerabilityDetailResult(
    val detail: VulnerabilityDetailDto,
    val isOfflineMode: Boolean
)

data class DashboardOverview(
    val criticalCount: Int,
    val pendingCount: Int,
    val totalActiveCount: Int,
    val resolvedCount: Int,
    val highCount: Int,
    val mediumCount: Int,
    val lowCount: Int,
    val systemsCount: Int,
    val providersAtRiskCount: Int,
    val recentFindings: List<VulnerabilityEntity>,
    val isOfflineMode: Boolean
) {
    val globalRiskLabel: String
        get() = when {
            criticalCount >= 3 -> "Riesgo Global: Alto"
            criticalCount >= 1 || highCount >= 2 -> "Riesgo Global: Medio-Alto"
            mediumCount >= 1 -> "Riesgo Global: Medio"
            else -> "Riesgo Global: Bajo"
        }
}

data class DemoAccount(
    val username: String,
    val password: String,
    val userId: Int,
    val fullName: String,
    val role: String,
    val email: String
)

/**
 * Normalizes Figma/corporate emails and usernames to backend RBAC account identifiers.
 */
fun normalizeLoginIdentifier(raw: String): String {
    val trimmed = raw.trim()
    return when (trimmed.lowercase(Locale.ROOT)) {
        "alejandro@empresa.com", "admin.dora@vulnfollowup.eu", "admin@empresa.com" -> "admin_dora"
        "elena.silva@empresa.com", "analyst.soc@vulnfollowup.eu", "analista@empresa.com" -> "analyst_soc"
        "carlos.mendez@cliente-fin.com", "auditor.dora@vulnfollowup.eu", "lector@empresa.com" -> "auditor_viewer"
        else -> trimmed
    }
}

val OFFICIAL_DEMO_ACCOUNTS: List<DemoAccount> = listOf(
    DemoAccount(
        username = "admin_dora",
        password = "AdminDora#2026!",
        userId = 1,
        fullName = "Alejandro Martín",
        role = "ADMIN",
        email = "alejandro@empresa.com"
    ),
    DemoAccount(
        username = "analyst_soc",
        password = "AnalystSoc#2026!",
        userId = 2,
        fullName = "Elena Silva",
        role = "ANALYST",
        email = "elena.silva@empresa.com"
    ),
    DemoAccount(
        username = "auditor_viewer",
        password = "ViewerDora#2026!",
        userId = 4,
        fullName = "Carlos Méndez",
        role = "VIEWER",
        email = "carlos.mendez@cliente-fin.com"
    )
)

/**
 * Single Source of Truth repository implementing Network-First with SQLite Room
 * Offline Cache Fallback for field incident analysts.
 */
class VulnRepository(
    private val api: VulnFollowUpApi,
    private val dao: VulnerabilityDao,
    private val sessionManager: SessionManager
) {
    private val gson = Gson()

    suspend fun login(usernameOrEmail: String, password: String): Result<UserSession> {
        val normalizedUser = normalizeLoginIdentifier(usernameOrEmail)
        return try {
            val res = api.login(LoginRequestDto(username = normalizedUser, password = password))
            val session = UserSession(
                accessToken = res.accessToken,
                userId = res.user?.id ?: res.userId,
                username = res.user?.username ?: res.username,
                fullName = res.user?.fullName ?: res.username,
                role = res.user?.role ?: res.role,
                email = res.user?.email,
                isOfflineDemo = false
            )
            sessionManager.saveSession(session)
            Result.success(session)
        } catch (e: IOException) {
            // Strict rule: offline demo fallback applies ONLY on network unreachable (IOException),
            // never on HTTP 401/403 responses from a live backend.
            val matched = OFFICIAL_DEMO_ACCOUNTS.firstOrNull {
                it.username.equals(normalizedUser, ignoreCase = true) && it.password == password
            }
            if (matched != null) {
                ensureDemoSeedDataIfEmpty()
                val demoSession = UserSession(
                    accessToken = "offline-demo-jwt-${matched.role.lowercase(Locale.ROOT)}",
                    userId = matched.userId,
                    username = matched.username,
                    fullName = matched.fullName,
                    role = matched.role,
                    email = matched.email,
                    isOfflineDemo = true
                )
                sessionManager.saveSession(demoSession)
                Result.success(demoSession)
            } else {
                Result.failure(
                    Exception(
                        "Sin conexión con el backend HTTPS. Usa una cuenta demo válida o revisa que Spring Boot esté activo."
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseFriendlyError(e)))
        }
    }

    suspend fun restoreBiometricSession(session: UserSession) {
        if (session.isOfflineDemo) {
            ensureDemoSeedDataIfEmpty()
        }
        sessionManager.saveSession(session)
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    suspend fun ensureDemoSeedDataIfEmpty() {
        val existing = dao.queryCached(null, null, null)
        if (existing.isEmpty()) {
            dao.upsertAll(buildOfflineDemoSeed(System.currentTimeMillis()))
        }
    }

    suspend fun loadDashboardOverview(): Result<DashboardOverview> {
        val syncResult = loadVulnerabilities(severity = null, status = null, search = null)
        val items = syncResult.getOrNull()?.items ?: dao.queryCached(null, null, null)
        var isOffline = syncResult.getOrNull()?.isOfflineMode ?: true

        val remoteSummary = try {
            api.getDashboardSummary()
        } catch (_: Exception) {
            null
        }

        if (remoteSummary != null) {
            isOffline = false
            val activeItems = items.filter { it.status == "ABIERTA" || it.status == "PENDIENTE DE REMEDIACIÓN" }
            val crit = (remoteSummary.bySeverity["CRITICAL"] ?: activeItems.count { it.severity == "CRITICAL" }.toLong()).toInt()
            val high = (remoteSummary.bySeverity["HIGH"] ?: activeItems.count { it.severity == "HIGH" }.toLong()).toInt()
            val med = (remoteSummary.bySeverity["MEDIUM"] ?: activeItems.count { it.severity == "MEDIUM" }.toLong()).toInt()
            val low = (remoteSummary.bySeverity["LOW"] ?: activeItems.count { it.severity == "LOW" }.toLong()).toInt()
            val pending = (remoteSummary.byStatus["PENDIENTE DE REMEDIACIÓN"] ?: items.count { it.status == "PENDIENTE DE REMEDIACIÓN" }.toLong()).toInt()
            val resolved = ((remoteSummary.byStatus["RESUELTA"] ?: 0L) + (remoteSummary.byStatus["CERRADA"] ?: 0L)).toInt()
            val totalActive = remoteSummary.openAndPendingCount.toInt().coerceAtLeast(activeItems.size)
            val systems = items.sumOf { it.affectedAssetsCount }.coerceAtLeast(1)

            return Result.success(
                DashboardOverview(
                    criticalCount = crit,
                    pendingCount = pending,
                    totalActiveCount = totalActive,
                    resolvedCount = resolved,
                    highCount = high,
                    mediumCount = med,
                    lowCount = low,
                    systemsCount = systems,
                    providersAtRiskCount = remoteSummary.providersAtRiskCount.toInt(),
                    recentFindings = activeItems.ifEmpty { items }.take(5),
                    isOfflineMode = false
                )
            )
        }

        if (items.isEmpty()) {
            val error = syncResult.exceptionOrNull()
                ?: Exception("No hay datos de vulnerabilidades disponibles.")
            return Result.failure(error)
        }

        val activeItems = items.filter { it.status != "RESUELTA" && it.status != "CERRADA" }
        val pool = activeItems.ifEmpty { items }
        return Result.success(
            DashboardOverview(
                criticalCount = pool.count { it.severity == "CRITICAL" },
                pendingCount = items.count { it.status == "PENDIENTE DE REMEDIACIÓN" || it.status == "ABIERTA" },
                totalActiveCount = activeItems.size,
                resolvedCount = items.count { it.status == "RESUELTA" || it.status == "CERRADA" },
                highCount = pool.count { it.severity == "HIGH" },
                mediumCount = pool.count { it.severity == "MEDIUM" },
                lowCount = pool.count { it.severity == "LOW" },
                systemsCount = items.mapNotNull { it.primaryProviderName }.distinct().size.coerceAtLeast(4),
                providersAtRiskCount = items.filter {
                    (it.severity == "CRITICAL" || it.severity == "HIGH") &&
                        (it.status == "ABIERTA" || it.status == "PENDIENTE DE REMEDIACIÓN")
                }.mapNotNull { it.primaryProviderName }.distinct().size,
                recentFindings = pool.take(4),
                isOfflineMode = isOffline
            )
        )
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
        justification: String
    ): Result<VulnerabilityDetailDto> {
        return try {
            val updated = api.updateVulnerabilityStatus(
                id = id,
                request = StatusTransitionRequestDto(
                    newStatus = newStatus,
                    justification = justification.trim()
                )
            )
            dao.upsertOne(updated.toEntity(System.currentTimeMillis()))
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception(parseFriendlyError(e)))
        }
    }

    suspend fun fetchRemoteCsvExport(severity: String?, status: String?): String? {
        return try {
            val body = api.exportReport(
                format = "CSV",
                severity = severity?.takeIf { it.isNotBlank() },
                status = status?.takeIf { it.isNotBlank() }
            )
            body.string()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun askAiAssistant(
        prompt: String,
        history: List<AiChatTurnDto> = emptyList()
    ): Result<AiChatResponseDto> {
        return try {
            val response = api.chatWithAssistant(
                AiChatRequestDto(
                    prompt = prompt.trim(),
                    history = history
                )
            )
            Result.success(response)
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

    companion object {
        fun buildOfflineDemoSeed(syncedAt: Long): List<VulnerabilityEntity> = listOf(
            VulnerabilityEntity(
                id = 1042,
                internalCode = "VFU-1042",
                cveId = "CVE-2026-1042",
                title = "Inyección SQL",
                description = "Consulta SQL sin parametrizar detectada en el portal de clientes en producción. Permite exposición potencial de registros de clientes bajo condiciones específicas.",
                status = "PENDIENTE DE REMEDIACIÓN",
                cvssVersion = "4.0",
                cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:H/VI:H/VA:H/SC:N/SI:N/SA:N",
                cvssScore = 9.8,
                severity = "CRITICAL",
                remediationPlan = "Sustituir concatenación por PreparedStatements parametrizados y aplicar regla WAF de contención.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-12-06",
                targetRemediationDate = "2026-12-10",
                affectedAssetsCount = 2,
                primaryProviderName = "Portal de clientes · Producción",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 831,
                internalCode = "VFU-0831",
                cveId = "CVE-2026-0831",
                title = "Cross-site scripting (XSS)",
                description = "Sanitización insuficiente de salida HTML en el panel de administración web que afecta a sesiones autenticadas.",
                status = "ABIERTA",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:L/UI:R/S:C/C:H/I:L/A:N",
                cvssScore = 8.2,
                severity = "HIGH",
                remediationPlan = "Aplicar codificación contextual y cabecera Content-Security-Policy estricta.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-12-05",
                targetRemediationDate = "2026-12-18",
                affectedAssetsCount = 1,
                primaryProviderName = "Panel de administración · Web",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 726,
                internalCode = "VFU-0726",
                cveId = "CVE-2026-0726",
                title = "Configuración TLS insegura",
                description = "El terminador TLS de la API de pagos permite cifrados heredados TLS 1.2 CBC no recomendados bajo directrices DORA.",
                status = "PENDIENTE DE REMEDIACIÓN",
                cvssVersion = "4.0",
                cvssVector = "CVSS:4.0/AV:N/AC:H/AT:P/PR:N/UI:N/VC:L/VI:L/VA:N/SC:N/SI:N/SA:N",
                cvssScore = 6.5,
                severity = "MEDIUM",
                remediationPlan = "Habilitar exclusivamente TLS 1.3 con suites AEAD en api-prod-02.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-12-04",
                targetRemediationDate = "2026-12-28",
                affectedAssetsCount = 1,
                primaryProviderName = "API de pagos · api-prod-02",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 618,
                internalCode = "VFU-0618",
                cveId = "CVE-2026-0618",
                title = "Exposición de información",
                description = "Cabeceras HTTP del servidor web exponen versión exacta del motor inverso en respuestas de error.",
                status = "RESUELTA",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:L/I:N/A:N",
                cvssScore = 3.1,
                severity = "LOW",
                remediationPlan = "Ocultar server_tokens y normalizar páginas de error en web-prod-01.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-12-03",
                targetRemediationDate = "2026-12-20",
                affectedAssetsCount = 1,
                primaryProviderName = "Servidor web · web-prod-01",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 12,
                internalCode = "VFU-0012",
                cveId = "CVE-2024-21762",
                title = "RCE en API de pagos HostingSur",
                description = "Escritura fuera de límites en la pasarela TLS gestionada por HostingSur S.L. que da servicio al activo «API de pagos». Revisión contractual DORA pendiente.",
                status = "PENDIENTE DE REMEDIACIÓN",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                cvssScore = 9.8,
                severity = "CRITICAL",
                remediationPlan = "Aplicar parche de emergencia en pasarela SSL/TLS y mantener mitigación WAF.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-02-10",
                targetRemediationDate = "2026-03-01",
                affectedAssetsCount = 2,
                primaryProviderName = "HostingSur S.L.",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 2,
                internalCode = "VFU-0002",
                cveId = "CVE-2024-3400",
                title = "Inyección de comandos en gateway perimetral",
                description = "Fallo crítico en interfaz de telemetría del cortafuegos perimetral gestionado por CyberShield Managed SOC.",
                status = "PENDIENTE DE REMEDIACIÓN",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:C/C:H/I:H/A:H",
                cvssScore = 10.0,
                severity = "CRITICAL",
                remediationPlan = "Desactivar telemetría de dispositivo y desplegar hotfix oficial.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-01-15",
                targetRemediationDate = "2026-01-18",
                affectedAssetsCount = 1,
                primaryProviderName = "CyberShield Managed SOC",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 10,
                internalCode = "VFU-0010",
                cveId = "CVE-2024-21626",
                title = "Escape de contenedor runc por descriptor de fichero",
                description = "Fuga de descriptor en runtime runc que puede comprometer el aislamiento entre cargas Kubernetes.",
                status = "ABIERTA",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:L/AC:L/PR:N/UI:R/S:C/C:H/I:H/A:H",
                cvssScore = 8.6,
                severity = "HIGH",
                remediationPlan = "Actualizar runtime runc >= 1.1.12 en nodos de producción.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-02-05",
                targetRemediationDate = "2026-02-20",
                affectedAssetsCount = 2,
                primaryProviderName = "HostingSur S.L.",
                lastSyncedAt = syncedAt
            ),
            VulnerabilityEntity(
                id = 15,
                internalCode = "VFU-0015",
                cveId = "CVE-2024-22243",
                title = "Redirección abierta en analizador URL",
                description = "Procesamiento permisivo de URLs externas en UriComponentsBuilder.",
                status = "ABIERTA",
                cvssVersion = "4.0",
                cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:P/VC:L/VI:L/VA:N/SC:N/SI:N/SA:N",
                cvssScore = 5.1,
                severity = "MEDIUM",
                remediationPlan = "Actualizar Spring Framework y restringir dominios permitidos.",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-02-14",
                targetRemediationDate = "2026-03-14",
                affectedAssetsCount = 2,
                primaryProviderName = "CloudScale Europe S.A.",
                lastSyncedAt = syncedAt
            )
        )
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
        auditTrail = emptyList()
    )
