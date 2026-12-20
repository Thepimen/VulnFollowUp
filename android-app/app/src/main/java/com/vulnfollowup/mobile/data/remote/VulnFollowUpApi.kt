package com.vulnfollowup.mobile.data.remote

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit client contract bound to Spring Boot REST controllers (`/api/...`).
 */
interface VulnFollowUpApi {

    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): LoginResponseDto

    @GET("api/vulnerabilities")
    suspend fun getVulnerabilities(
        @Query("severity") severity: String? = null,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String = "cvssScore,desc"
    ): PaginatedResponseDto<VulnerabilitySummaryDto>

    @GET("api/vulnerabilities/{id}")
    suspend fun getVulnerabilityById(
        @Path("id") id: Int
    ): VulnerabilityDetailDto

    @PATCH("api/vulnerabilities/{id}/status")
    suspend fun updateVulnerabilityStatus(
        @Path("id") id: Int,
        @Body request: StatusTransitionRequestDto
    ): VulnerabilityDetailDto

    @GET("api/dashboard/summary")
    suspend fun getDashboardSummary(): DashboardSummaryResponseDto {
        throw UnsupportedOperationException("getDashboardSummary no implementado")
    }

    @GET("api/providers")
    suspend fun getProviders(): List<IctProviderDto> {
        return emptyList()
    }

    @GET("api/reports/export")
    suspend fun exportReport(
        @Query("format") format: String = "CSV",
        @Query("severity") severity: String? = null,
        @Query("status") status: String? = null
    ): ResponseBody {
        throw UnsupportedOperationException("exportReport no implementado")
    }

    @POST("api/ai/chat")
    suspend fun chatWithAssistant(
        @Body request: AiChatRequestDto
    ): AiChatResponseDto {
        throw UnsupportedOperationException("chatWithAssistant no implementado")
    }
}
