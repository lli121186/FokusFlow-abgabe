package com.fokusflow.app.data.local

import android.util.Log
import com.fokusflow.app.data.remote.RefreshTokenRequest
import com.fokusflow.app.data.remote.TokenResponse
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

class AuthInterceptor(
    private val authTokenManager: AuthTokenManager,
    private val baseUrl: String,
    private val gson: Gson
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val requestPath = originalRequest.url.encodedPath

        if (isAuthEndpoint(requestPath)) {
            Log.d("AuthInterceptor", "Skipping auth for: $requestPath")
            return chain.proceed(originalRequest)
        }

        val token = runBlocking { authTokenManager.jwtToken.first() }
        val modifiedRequest = originalRequest.newBuilder()
            .apply {
                if (token != null) {
                    header("Authorization", "Bearer $token")
                } else {
                    Log.w("AuthInterceptor", "No JWT token found for request: $requestPath")
                }
                if (requestPath.startsWith("/api/v1/focus-blocks") || requestPath.startsWith("/api/v1/goals")) {
                    header("X-Workspace-Id", "personal")
                }
            }
            .build()

        val response = chain.proceed(modifiedRequest)
        if (response.code != 401) {
            return response
        }

        val refreshedToken = try {
            refreshAccessToken(chain)
        } catch (e: Exception) {
            Log.e("AuthInterceptor", "Token refresh failed after 401", e)
            null
        }

        if (refreshedToken == null) {
            runBlocking { authTokenManager.clearTokens() }
            return response
        }

        response.close()
        val retryRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer $refreshedToken")
            .apply {
                if (requestPath.startsWith("/api/v1/focus-blocks") || requestPath.startsWith("/api/v1/goals")) {
                    header("X-Workspace-Id", "personal")
                }
            }
            .build()
        return chain.proceed(retryRequest)
    }

    private fun isAuthEndpoint(path: String): Boolean {
        return path.contains("/auth/login") ||
            path.contains("/auth/register") ||
            path.contains("/auth/refresh") ||
            path.contains("/api/v1/auth/login") ||
            path.contains("/api/v1/auth/register") ||
            path.contains("/api/v1/auth/refresh")
    }

    private fun refreshAccessToken(chain: Interceptor.Chain): String? {
        val refreshToken = runBlocking { authTokenManager.refreshToken.first() } ?: return null
        val body = gson.toJson(RefreshTokenRequest(refreshToken))
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/api/v1/auth/refresh")
            .post(body)
            .build()

        chain.proceed(request).use { refreshResponse ->
            if (!refreshResponse.isSuccessful) {
                Log.w("AuthInterceptor", "Refresh failed with HTTP ${refreshResponse.code}")
                return null
            }
            val payload = refreshResponse.body?.string() ?: return null
            val tokenResponse = gson.fromJson(payload, TokenResponse::class.java)
            runBlocking { authTokenManager.saveJwtToken(tokenResponse.accessToken) }
            return tokenResponse.accessToken
        }
    }
}
