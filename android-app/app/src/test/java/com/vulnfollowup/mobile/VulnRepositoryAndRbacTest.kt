package com.vulnfollowup.mobile

import com.vulnfollowup.mobile.data.local.SessionStorage
import com.vulnfollowup.mobile.data.local.UserSession
import com.vulnfollowup.mobile.data.local.VulnerabilityDao
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import com.vulnfollowup.mobile.data.remote.LoginRequestDto
import com.vulnfollowup.mobile.data.remote.LoginResponseDto
import com.vulnfollowup.mobile.data.remote.PaginatedResponseDto
import com.vulnfollowup.mobile.data.remote.RemediationCommentDto
import com.vulnfollowup.mobile.data.remote.StatusTransitionRequestDto
import com.vulnfollowup.mobile.data.remote.UserSummaryDto
import com.vulnfollowup.mobile.data.remote.VulnFollowUpApi
import com.vulnfollowup.mobile.data.remote.VulnerabilityDetailDto
import com.vulnfollowup.mobile.data.remote.VulnerabilitySummaryDto
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.ui.detail.resolveAllowedNextStatuses
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class VulnRepositoryAndRbacTest {

    private class FakeSessionStorage : SessionStorage {
        var saved: UserSession? = null
        override fun currentAccessToken(): String? = saved?.accessToken
        override suspend fun saveSession(session: UserSession) {
            saved = session
        }
        override suspend fun clearSession() {
            saved = null
        }
    }

    private class FakeVulnerabilityDao : VulnerabilityDao {
        private val store = linkedMapOf<Int, VulnerabilityEntity>()

        override suspend fun queryCached(
            severity: String?,
            status: String?,
            search: String?
        ): List<VulnerabilityEntity> = store.values
            .filter { severity == null || it.severity == severity }
            .filter { status == null || it.status == status }
            .filter {
                search == null ||
                    it.internalCode.contains(search, ignoreCase = true) ||
                    (it.cveId?.contains(search, ignoreCase = true) == true) ||
                    it.title.contains(search, ignoreCase = true) ||
                    (it.primaryProviderName?.contains(search, ignoreCase = true) == true)
            }
            .sortedWith(compareByDescending<VulnerabilityEntity> { it.cvssScore }.thenBy { it.id })

        override suspend fun getById(id: Int): VulnerabilityEntity? = store[id]

        override suspend fun upsertAll(items: List<VulnerabilityEntity>) {
            items.forEach { store[it.id] = it }
        }

        override suspend fun upsertOne(item: VulnerabilityEntity) {
            store[item.id] = item
        }

        override suspend fun updateLocalStatus(id: Int, newStatus: String, syncedAt: Long) {
            store[id]?.let { store[id] = it.copy(status = newStatus, lastSyncedAt = syncedAt) }
        }
    }

    private class FakeVulnApi(
        var listBehavior: suspend () -> PaginatedResponseDto<VulnerabilitySummaryDto> = {
            PaginatedResponseDto(emptyList(), 0, 50, 0, 0, true)
        },
        var detailBehavior: suspend (Int) -> VulnerabilityDetailDto = { throw IOException("offline") },
        var transitionBehavior: suspend (Int, StatusTransitionRequestDto) -> VulnerabilityDetailDto = { _, _ ->
            throw IOException("offline")
        }
    ) : VulnFollowUpApi {
        var lastTransitionRequest: StatusTransitionRequestDto? = null

        override suspend fun login(request: LoginRequestDto): LoginResponseDto = LoginResponseDto(
            accessToken = "jwt-demo-token",
            tokenType = "Bearer",
            expiresInSeconds = 3600,
            user = UserSummaryDto(2, request.username, "analyst@vulnfollowup.eu", "Analyst", "ANALYST"),
            userId = 2,
            username = request.username,
            role = "ANALYST",
            authenticated = true
        )

        override suspend fun getVulnerabilities(
            severity: String?,
            status: String?,
            search: String?,
            page: Int,
            size: Int,
            sort: String
        ): PaginatedResponseDto<VulnerabilitySummaryDto> = listBehavior()

        override suspend fun getVulnerabilityById(id: Int): VulnerabilityDetailDto = detailBehavior(id)

        override suspend fun updateVulnerabilityStatus(
            id: Int,
            request: StatusTransitionRequestDto
        ): VulnerabilityDetailDto {
            lastTransitionRequest = request
            return transitionBehavior(id, request)
        }
    }

    private fun sampleSummary(id: Int = 12) = VulnerabilitySummaryDto(
        id = id,
        internalCode = "VFU-0012",
        cveId = "CVE-2024-21762",
        title = "RCE en API de pagos de HostingSur",
        status = "PENDIENTE DE REMEDIACIÓN",
        cvssVersion = "3.1",
        cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
        cvssScore = 9.8,
        severity = "CRITICAL",
        assignedTo = 2,
        assignedUsername = "analyst_soc",
        discoveredAt = "2026-02-10",
        targetRemediationDate = "2026-03-01",
        affectedAssetsCount = 1,
        primaryProviderName = "HostingSur S.L."
    )

    @Test
    fun networkSuccessPersistsEntitiesIntoRoomCache() = runBlocking {
        val dao = FakeVulnerabilityDao()
        val api = FakeVulnApi(
            listBehavior = {
                PaginatedResponseDto(
                    content = listOf(sampleSummary()),
                    page = 0,
                    size = 50,
                    totalElements = 1,
                    totalPages = 1,
                    last = true
                )
            }
        )
        val repo = VulnRepository(api, dao, FakeSessionStorage())

        val result = repo.loadVulnerabilities(null, null, null).getOrThrow()

        assertFalse(result.isOfflineMode)
        assertEquals(1, result.items.size)
        assertEquals("VFU-0012", dao.getById(12)?.internalCode)
    }

    @Test
    fun networkFailureFallsBackToRoomOfflineCache() = runBlocking {
        val dao = FakeVulnerabilityDao()
        dao.upsertOne(
            VulnerabilityEntity(
                id = 12,
                internalCode = "VFU-0012",
                cveId = "CVE-2024-21762",
                title = "RCE en API de pagos de HostingSur",
                description = "Cached description",
                status = "PENDIENTE DE REMEDIACIÓN",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                cvssScore = 9.8,
                severity = "CRITICAL",
                remediationPlan = "Aplicar hotfix",
                assignedUsername = "analyst_soc",
                discoveredAt = "2026-02-10",
                targetRemediationDate = "2026-03-01",
                affectedAssetsCount = 1,
                primaryProviderName = "HostingSur S.L.",
                lastSyncedAt = 1000L
            )
        )
        val api = FakeVulnApi(listBehavior = { throw IOException("No network") })
        val repo = VulnRepository(api, dao, FakeSessionStorage())

        val result = repo.loadVulnerabilities("CRITICAL", null, "HostingSur").getOrThrow()

        assertTrue(result.isOfflineMode)
        assertEquals(1, result.items.size)
        assertEquals("VFU-0012", result.items.first().internalCode)
    }

    @Test
    fun unauthorized401DoesNotMaskWithStaleCache() = runBlocking {
        val dao = FakeVulnerabilityDao()
        dao.upsertOne(
            VulnerabilityEntity(
                id = 12,
                internalCode = "VFU-0012",
                cveId = null,
                title = "Stale cached entry",
                description = null,
                status = "ABIERTA",
                cvssVersion = "3.1",
                cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                cvssScore = 9.8,
                severity = "CRITICAL",
                remediationPlan = null,
                assignedUsername = null,
                discoveredAt = null,
                targetRemediationDate = null,
                affectedAssetsCount = 1,
                primaryProviderName = "HostingSur S.L.",
                lastSyncedAt = 1000L
            )
        )
        val errorResponse = Response.error<PaginatedResponseDto<VulnerabilitySummaryDto>>(
            401,
            """{"code":"UNAUTHORIZED","message":"Token expirado"}"""
                .toResponseBody("application/json".toMediaType())
        )
        val api = FakeVulnApi(listBehavior = { throw HttpException(errorResponse) })
        val repo = VulnRepository(api, dao, FakeSessionStorage())

        val result = repo.loadVulnerabilities(null, null, null)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("401") == true)
    }

    @Test
    fun transitionStatusForwardsCommentAndEvidenceAndUpdatesRoom() = runBlocking {
        val dao = FakeVulnerabilityDao()
        val api = FakeVulnApi(
            transitionBehavior = { id, req ->
                VulnerabilityDetailDto(
                    id = id,
                    internalCode = "VFU-0012",
                    cveId = "CVE-2024-21762",
                    title = "RCE en API de pagos",
                    description = "Desc",
                    status = req.newStatus,
                    cvssVersion = "3.1",
                    cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
                    cvssScore = 9.8,
                    severity = "CRITICAL",
                    remediationPlan = "Parche",
                    assignedUsername = "analyst_soc",
                    discoveredAt = "2026-02-10",
                    targetRemediationDate = "2026-03-01",
                    resolvedAt = "2026-12-08T10:00:00Z",
                    affectedAssetsCount = 1,
                    primaryProviderName = "HostingSur S.L.",
                    comments = listOf(
                        RemediationCommentDto(
                            id = 1,
                            vulnerabilityId = id,
                            userId = 2,
                            username = "analyst_soc",
                            commentText = req.commentText ?: "",
                            evidenceUrl = req.evidenceUrl,
                            createdAt = "2026-12-08T10:00:00Z"
                        )
                    )
                )
            }
        )
        val repo = VulnRepository(api, dao, FakeSessionStorage())

        val updated = repo.transitionStatus(
            id = 12,
            newStatus = "RESUELTA",
            justification = "Parche aplicado y validado en preproducción",
            commentText = "Regla WAF verificada",
            evidenceUrl = "https://ci.vulnfollowup.eu/tickets/SEC-600"
        ).getOrThrow()

        assertEquals("RESUELTA", updated.status)
        assertEquals("Regla WAF verificada", api.lastTransitionRequest?.commentText)
        assertEquals("https://ci.vulnfollowup.eu/tickets/SEC-600", api.lastTransitionRequest?.evidenceUrl)
        assertEquals("RESUELTA", dao.getById(12)?.status)
    }

    @Test
    fun rbacLifecycleTransitionsEnforceAdminOnlyClosureAndViewerReadOnly() {
        assertTrue(resolveAllowedNextStatuses("ABIERTA", "VIEWER").isEmpty())
        assertTrue(resolveAllowedNextStatuses("RESUELTA", "VIEWER").isEmpty())

        assertEquals(listOf("ABIERTA"), resolveAllowedNextStatuses("RESUELTA", "ANALYST"))
        assertEquals(listOf("CERRADA", "ABIERTA"), resolveAllowedNextStatuses("RESUELTA", "ADMIN"))
        assertTrue(resolveAllowedNextStatuses("CERRADA", "ADMIN").isEmpty())
    }

    @Test
    fun userSessionFlagsMatchRbacRoles() {
        val admin = UserSession("t", 1, "admin_dora", "Admin", "ADMIN")
        val analyst = UserSession("t", 2, "analyst_soc", "Analyst", "ANALYST")
        val viewer = UserSession("t", 4, "auditor_viewer", "Viewer", "VIEWER")

        assertTrue(admin.canWrite && admin.isAdmin)
        assertTrue(analyst.canWrite && !analyst.isAdmin)
        assertFalse(viewer.canWrite || viewer.isAdmin)
    }
}
