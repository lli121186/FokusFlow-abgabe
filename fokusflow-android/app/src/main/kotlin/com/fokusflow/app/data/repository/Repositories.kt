package com.fokusflow.app.data.repository

import com.fokusflow.app.domain.models.*
import com.fokusflow.app.data.remote.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import android.util.Log

// Helper function for safe API calls
suspend inline fun <T> safeApiCall(
    callName: String,
    crossinline apiCall: suspend () -> T
): T? {
    return try {
        apiCall()
    } catch (e: Exception) {
        Log.e("API_CALL", "Error in $callName: ${e.message}", e)
        null
    }
}

class FocusRepository(private val focusService: FocusService) {
    fun getBlocks(): Flow<List<FocusBlock>> = flow {
        val result = safeApiCall("getBlocks") { focusService.getBlocks() }
        emit(result ?: emptyList())
    }
    
    fun getCurrentFocusBlock(): Flow<FocusBlock?> = flow {
        val response = safeApiCall("getCurrentFocusBlock") { focusService.getCurrentFocusBlock() }
        val body = if (response?.isSuccessful == true) response.body() else null
        emit(body)
    }
    
    fun getCurrentFocusBlockAndroid(): Flow<FocusBlock?> = flow {
        val response = safeApiCall("getCurrentFocusBlockAndroid") { focusService.getCurrentFocusBlockAndroid() }
        val body = if (response?.isSuccessful == true) response.body() else null
        emit(body)
    }
    
    suspend fun createFocusBlock(focusBlock: FocusBlock): FocusBlock {
        return focusService.createFocusBlock(focusBlock)
    }
    
    suspend fun updateFocusBlock(id: String, focusBlock: FocusBlock): FocusBlock {
        return focusService.updateFocusBlock(id, focusBlock)
    }
    
    suspend fun startFocusBlock(id: String): Map<String, Any> {
        return focusService.startFocusBlock(id)
    }
    
    suspend fun finishFocusBlock(id: String): Map<String, Any> {
        return focusService.finishFocusBlock(id)
    }
}

class GoalsRepository(private val goalsService: GoalsService) {
    fun getDailyGoals(): Flow<List<DayGoal>> = flow {
        val result = safeApiCall("getDailyGoals") { goalsService.getDailyGoals() }
        emit(result ?: emptyList())
    }
    
    fun getDailyGoalsAndroid(): Flow<List<DayGoal>> = flow {
        val result = safeApiCall("getDailyGoalsAndroid") { goalsService.getDailyGoalsAndroid() }
        emit(result ?: emptyList())
    }
    
    suspend fun createGoal(goal: DayGoal): DayGoal {
        return goalsService.createGoal(goal)
    }
    
    suspend fun updateGoal(id: String, goal: DayGoal): DayGoal {
        return goalsService.updateGoal(id, goal)
    }
    
    suspend fun scoreGoal(id: String, score: Int): DayGoal {
        return goalsService.scoreGoal(id, mapOf("score" to score))
    }
}

class ReflectionsRepository(private val reflectionsService: ReflectionsService) {
    fun getReflections(): Flow<List<Reflection>> = flow {
        val result = safeApiCall("getReflections") { reflectionsService.getReflections() }
        emit(result ?: emptyList())
    }
    
    suspend fun createReflection(reflection: Reflection): Reflection {
        return reflectionsService.createReflection(reflection)
    }
    
    fun getDaySummary(): Flow<DayReview> = flow {
        val result = safeApiCall("getDaySummary") { reflectionsService.getDaySummary() }
        emit(result ?: DayReview())
    }
}

class PreferencesRepository(private val preferencesService: PreferencesService) {
    fun getMyPreferences(): Flow<UserPreferences> = flow {
        val result = safeApiCall("getMyPreferences") { preferencesService.getMyPreferences() }
        emit(result ?: UserPreferences(id = "", name = "User", email = ""))
    }
    
    suspend fun updatePreferences(preferences: UserPreferences): UserPreferences {
        return preferencesService.updatePreferences(preferences)
    }
}

class NotificationsRepository(private val notificationService: NotificationService) {
    suspend fun registerFcmToken(token: String): Map<String, Any>? {
        // Verwende safeApiCall, damit HTTP-Fehler nicht als unhandled Exception hochgehen
        return safeApiCall("registerFcmToken") {
            notificationService.registerFcmToken(mapOf("fcmToken" to token))
        }
    }
    
    fun getNotifications(): Flow<List<PushNotification>> = flow {
        emit(notificationService.getNotifications())
    }
    
    suspend fun markAsRead(id: String): PushNotification {
        return notificationService.markAsRead(id)
    }
}
