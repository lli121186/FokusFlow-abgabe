package com.fokusflow.app.data.remote

import retrofit2.http.POST
import retrofit2.http.Body

interface AuthService {
    @POST("api/v1/auth/login")
    suspend fun login(@Body credentials: LoginRequest): LoginResponse
    
    @POST("api/v1/auth/register")
    suspend fun register(@Body registration: RegistrationRequest): RegistrationResponse
    
    @POST("api/v1/auth/refresh")
    suspend fun refreshToken(@Body refreshRequest: RefreshTokenRequest): TokenResponse
    
    @POST("api/v1/auth/logout")
    suspend fun logout(): Map<String, Any>
}

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegistrationRequest(
    val email: String,
    val password: String,
    val username: String
)

data class LoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val expiresIn: Long
)

data class RefreshTokenRequest(
    val refreshToken: String
)

data class TokenResponse(
    val accessToken: String,
    val expiresIn: Long
)

data class RegistrationResponse(
    val id: String? = null,
    val userId: String? = null,
    val email: String? = null,
    val message: String? = null
)
