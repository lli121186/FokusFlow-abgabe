package com.fokusflow.app.data.remote

import retrofit2.http.*
import com.fokusflow.app.domain.models.*

interface FocusService {
    @GET("api/v1/focus-blocks")
    suspend fun getBlocks(): List<FocusBlock>
    
    @GET("api/v1/focus-blocks/current")
    suspend fun getCurrentFocusBlock(): retrofit2.Response<FocusBlock>
    
    @GET("api/v1/focus-blocks/current")
    suspend fun getCurrentFocusBlockAndroid(): retrofit2.Response<FocusBlock>
    
    @POST("api/v1/focus-blocks")
    suspend fun createFocusBlock(@Body focusBlock: FocusBlock): FocusBlock
    
    @PUT("api/v1/focus-blocks/{id}")
    suspend fun updateFocusBlock(
        @Path("id") id: String,
        @Body focusBlock: FocusBlock
    ): FocusBlock
    
    @PATCH("api/v1/focus-blocks/{id}/start")
    suspend fun startFocusBlock(@Path("id") id: String): Map<String, Any>
    
    @PATCH("api/v1/focus-blocks/{id}/finish")
    suspend fun finishFocusBlock(@Path("id") id: String): Map<String, Any>
}

interface GoalsService {
    @GET("api/v1/goals/daily")
    suspend fun getDailyGoals(): List<DayGoal>
    
    @GET("api/v1/goals/daily/android")
    suspend fun getDailyGoalsAndroid(): List<DayGoal>
    
    @POST("api/v1/goals")
    suspend fun createGoal(@Body goal: DayGoal): DayGoal
    
    @PUT("api/v1/goals/{id}")
    suspend fun updateGoal(
        @Path("id") id: String,
        @Body goal: DayGoal
    ): DayGoal
    
    @PUT("api/v1/goals/{id}/score")
    suspend fun scoreGoal(
        @Path("id") id: String,
        @Body scoreData: Map<String, Int>
    ): DayGoal
}

interface ReflectionsService {
    @GET("reflection/api/v1/reflections")
    suspend fun getReflections(): List<Reflection>
    
    @POST("reflection/api/v1/reflections")
    suspend fun createReflection(@Body reflection: Reflection): Reflection
    
    @GET("reflection/api/v1/reflections/summary")
    suspend fun getDaySummary(): DayReview
}

interface PreferencesService {
    @GET("api/v1/preferences/me")
    suspend fun getMyPreferences(): UserPreferences
    
    @PUT("api/v1/preferences/me")
    suspend fun updatePreferences(@Body preferences: UserPreferences): UserPreferences
}

interface NotificationService {
    @POST("api/v1/notifications/fcm-token")
    suspend fun registerFcmToken(@Body tokenData: Map<String, String>): Map<String, Any>
    
    @GET("api/v1/notifications")
    suspend fun getNotifications(@Query("limit") limit: Int = 20): List<PushNotification>
    
    @PUT("api/v1/notifications/{id}/read")
    suspend fun markAsRead(@Path("id") id: String): PushNotification
}
