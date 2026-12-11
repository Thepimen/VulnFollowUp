package com.vulnfollowup.mobile.data.remote

import com.vulnfollowup.mobile.BuildConfig
import com.vulnfollowup.mobile.data.local.SessionManager
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/**
 * Intercepts outbound requests to attach the JWT Bearer token and clears expired
 * sessions automatically upon receiving `401 Unauthorized` from Spring Security.
 */
class AuthInterceptor(
    private val sessionManager: SessionManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        val isPublicEndpoint = path.endsWith("/api/auth/login") || path.endsWith("/api/health")

        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")

        if (!isPublicEndpoint) {
            val token = sessionManager.currentAccessToken()
            if (!token.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $token")
            }
        }

        val response = chain.proceed(requestBuilder.build())
        if (!isPublicEndpoint && response.code == 401) {
            sessionManager.clearSessionAsync()
        }
        return response
    }
}

object NetworkModule {

    fun createApi(sessionManager: SessionManager): VulnFollowUpApi {
        val okHttpBuilder = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            okHttpBuilder.addInterceptor(logging)
            configureDebugSelfSignedTls(okHttpBuilder)
        }

        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(VulnFollowUpApi::class.java)
    }

    /**
     * ACADEMIC / LOCAL DEV ONLY (`BuildConfig.DEBUG == true`):
     * Trusts the local self-signed PKCS12 certificate generated with `keytool`
     * for Android Emulator (`10.0.2.2`), loopback (`localhost` / `127.0.0.1`), or local LAN IPs.
     * Release builds strictly use Android's default system CA store and hostname verifier.
     */
    private fun configureDebugSelfSignedTls(builder: OkHttpClient.Builder) {
        val devTrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(devTrustManager), SecureRandom())
        }

        builder.sslSocketFactory(sslContext.socketFactory, devTrustManager)
        builder.hostnameVerifier { hostname, session ->
            val isLocalDevHost = hostname == "10.0.2.2" ||
                hostname == "localhost" ||
                hostname == "127.0.0.1" ||
                hostname.startsWith("192.168.") ||
                hostname.startsWith("10.")
            isLocalDevHost || HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session)
        }
    }
}
