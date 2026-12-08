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

data class RemediationCommentDto(
    val id: Int,
    val vulnerabilityId: Int,
    val userId: Int,
    val username: String,
    val commentText: String,
    val evidenceUrl: String?,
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
    val comments: List<RemediationCommentDto> = emptyList(),
    val auditTrail: List<AuditLogDto> = emptyList()
)

data class StatusTransitionRequestDto(
    val newStatus: String,
    val justification: String,
    val commentText: String? = null,
    val evidenceUrl: String? = null
)

data class ApiErrorDto(
    val status: Int?,
    val error: String?,
    val code: String?,
    val message: String?
)
