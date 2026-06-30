package com.fokusflow.app.data.repository

import com.fokusflow.app.data.remote.AuthService
import com.fokusflow.app.data.remote.LoginRequest
import com.fokusflow.app.data.remote.RegistrationRequest
import com.fokusflow.app.data.remote.LoginResponse
import com.fokusflow.app.data.local.AuthTokenManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first

class AuthRepository(
    private val authService: AuthService,
    private val authTokenManager: AuthTokenManager
) {
    
    fun getJwtToken(): Flow<String?> = authTokenManager.jwtToken
    
    suspend fun login(email: String, password: String): Result<LoginResponse> {
        return try {
            val response = authService.login(LoginRequest(email, password))
            authTokenManager.saveJwtToken(response.accessToken)
            authTokenManager.saveRefreshToken(response.refreshToken)
            authTokenManager.saveUserId(response.userId)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun register(email: String, password: String, name: String): Result<LoginResponse> {
        return try {
            authService.register(RegistrationRequest(email, password, name))
            val response = authService.login(LoginRequest(email, password))
            authTokenManager.saveJwtToken(response.accessToken)
            authTokenManager.saveRefreshToken(response.refreshToken)
            authTokenManager.saveUserId(response.userId)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun logout() {
        try {
            authService.logout()
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Logout failed", e)
        } finally {
            authTokenManager.clearTokens()
        }
    }
    
    suspend fun isLoggedIn(): Boolean {
        return authTokenManager.jwtToken.first() != null
    }
}
