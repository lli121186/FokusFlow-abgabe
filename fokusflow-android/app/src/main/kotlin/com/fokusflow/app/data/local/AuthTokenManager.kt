package com.fokusflow.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.authDataStore by preferencesDataStore(name = "auth_preferences")

class AuthTokenManager(private val context: Context) {
    private val JWT_TOKEN_KEY = stringPreferencesKey("jwt_token")
    private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
    private val FCM_TOKEN_KEY = stringPreferencesKey("fcm_token")
    private val USER_ID_KEY = stringPreferencesKey("user_id")
    
    val jwtToken: Flow<String?> = context.authDataStore.data.map { it[JWT_TOKEN_KEY] }
    val refreshToken: Flow<String?> = context.authDataStore.data.map { it[REFRESH_TOKEN_KEY] }
    val fcmToken: Flow<String?> = context.authDataStore.data.map { it[FCM_TOKEN_KEY] }
    val userId: Flow<String?> = context.authDataStore.data.map { it[USER_ID_KEY] }
    
    suspend fun saveJwtToken(token: String) {
        context.authDataStore.edit { it[JWT_TOKEN_KEY] = token }
    }

    suspend fun saveRefreshToken(token: String) {
        context.authDataStore.edit { it[REFRESH_TOKEN_KEY] = token }
    }
    
    suspend fun saveFcmToken(token: String) {
        context.authDataStore.edit { it[FCM_TOKEN_KEY] = token }
    }
    
    suspend fun saveUserId(id: String) {
        context.authDataStore.edit { it[USER_ID_KEY] = id }
    }
    
    suspend fun clearTokens() {
        context.authDataStore.edit {
            it.remove(JWT_TOKEN_KEY)
            it.remove(REFRESH_TOKEN_KEY)
            it.remove(FCM_TOKEN_KEY)
            it.remove(USER_ID_KEY)
        }
    }
}
