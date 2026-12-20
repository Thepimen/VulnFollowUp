package com.vulnfollowup.mobile.data.remote

/**
 * 1:1 DTO contracts aligned with Spring Boot `com.vulnfollowup.dto.ApiDtos`
 * and `com.vulnfollowup.dto.LoginRequest`.
 */
data class LoginRequestDto(
    val username: String,
    val password: String
)

data class UserSummaryDto(
    val id: Int,
    val username: String,
    val email: String?,
    val fullName: String?,
    val role: String
)

data class LoginResponseDto(
    val accessToken: String,
    val tokenType: String,
    val expiresInSeconds: Long,
    val user: UserSummaryDto?,
    val userId: Int,
    val username: String,
    val role: String,
    val authenticated: Boolean
)

data class PaginatedResponseDto<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val last: Boolean
)

data class VulnerabilitySummaryDto(
    val id: Int,
    val internalCode: String,
    val cveId: String?,
    val title: String,
    val status: String,
    val cvssVersion: String,
    val cvssVector: String,
    val cvssScore: Double,
    val severity: String,
    val assignedTo: Int?,
    val assignedUsername: String?,
    val discoveredAt: String?,
    val targetRemediationDate: String?,
    val affectedAssetsCount: Int,
    val primaryProviderName: String?
)

data class AssetSummaryDto(
    val id: Int,
    val assetCode: String,
    val name: String,
    val assetType: String,
    val criticality: String,
    val environment: String,
    val providerName: String?
)

data class AuditLogDto(
    val id: Int,
    val vulnerabilityId: Int,
    val username: String,
    val actionType: String,
    val previousStatus: String?,
    val newStatus: String?,
    val justification: String,
    val createdAt: String
)

data class VulnerabilityDetailDto(
    val id: Int,
    val internalCode: String,
    val cveId: String?,
    val title: String,
    val description: String,
    val status: String,
    val cvssVersion: String,
    val cvssVector: String,
    val cvssScore: Double,
    val severity: String,
    val remediationPlan: String?,
    val assignedUsername: String?,
    val discoveredAt: String?,
    val targetRemediationDate: String?,
    val resolvedAt: String?,
    val affectedAssetsCount: Int,
    val primaryProviderName: String?,
    val affectedAssets: List<AssetSummaryDto> = emptyList(),
    val auditTrail: List<AuditLogDto> = emptyList()
)

data class StatusTransitionRequestDto(
    val newStatus: String,
    val justification: String,
    val commentText: String? = null
)

data class ApiErrorDto(
    val status: Int?,
    val error: String?,
    val code: String?,
    val message: String?
)

data class IctProviderDto(
    val id: Int,
    val providerCode: String,
    val name: String,
    val providedService: String,
    val criticality: String,
    val isCriticalThirdParty: Boolean = false,
    val contractReference: String? = null,
    val contractStatus: String? = null,
    val reviewDate: String? = null,
    val contactEmail: String? = null,
    val countryCode: String? = null,
    val slaAvailabilityPct: Double? = null,
    val managedAssetsCount: Int = 0,
    val activeCriticalHighVulnsCount: Int = 0,
    val doraRiskStatus: String? = null
)

data class DashboardSummaryResponseDto(
    val totalVulnerabilities: Long = 0,
    val openAndPendingCount: Long = 0,
    val criticalOpenCount: Long = 0,
    val providersAtRiskCount: Long = 0,
    val bySeverity: Map<String, Long> = emptyMap(),
    val byStatus: Map<String, Long> = emptyMap(),
    val providersAtRisk: List<IctProviderDto> = emptyList()
)

data class AiChatTurnDto(
    val role: String,
    val text: String
)

data class AiChatRequestDto(
    val prompt: String,
    val history: List<AiChatTurnDto> = emptyList()
)

data class AiChatResponseDto(
    val reply: String,
    val provider: String,
    val modelId: String? = null,
    val region: String? = null,
    val generatedAt: String? = null
)
