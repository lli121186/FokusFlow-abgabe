package com.fokusflow.app.domain.models

import java.time.LocalDateTime

data class DayGoal(
    val id: String,
    val userId: String? = null,
    val workspaceId: String? = null,
    val title: String,
    val completed: Boolean = false,
    val score: Int? = null,
    val goalDate: String? = null,  // Format: YYYY-MM-DD
    val createdAt: String? = null  // ISO String format from backend
)

data class FocusBlock(
    val id: String,
    val goal: String? = null, // Maps to backend 'goal' field (what we show as 'title' in UI)
    val startAt: String? = null, // Backend uses OffsetDateTime as ISO string
    val endAt: String? = null,
    val color: String? = null,
    val description: String? = null,
    val status: String? = "PLANNED", // PLANNED, STARTED, PAUSED, FINISHED
    val userId: String? = null,
    val workspaceId: String? = null,
    val planId: String? = null
) {
    // Computed properties for UI compatibility
    val title: String get() = goal ?: "Focus Block"
    val duration: Int get() {
        if (startAt != null && endAt != null) {
            try {
                val start = java.time.OffsetDateTime.parse(startAt)
                val end = java.time.OffsetDateTime.parse(endAt)
                return java.time.Duration.between(start, end).toMinutes().toInt()
            } catch (e: Exception) {
                return 25 // Default fallback
            }
        }
        return 25
    }
    val startTime: java.time.LocalDateTime? get() {
        return startAt?.let { java.time.OffsetDateTime.parse(it).toLocalDateTime() }
    }
    val endTime: java.time.LocalDateTime? get() {
        return endAt?.let { java.time.OffsetDateTime.parse(it).toLocalDateTime() }
    }
}

data class Reflection(
    val id: String,
    val score: Int,
    val note: String,
    // Backend liefert ISO-String (OffsetDateTime). We parse at the UI layer.
    val createdAt: String,
    val focusBlockId: String? = null
) {
    val createdAtLocal: LocalDateTime?
        get() = try {
            java.time.OffsetDateTime.parse(createdAt).toLocalDateTime()
        } catch (_: Exception) {
            try { LocalDateTime.parse(createdAt) } catch (_: Exception) { null }
        }
}

data class UserPreferences(
    val id: String,
    val name: String,
    val email: String,
    val language: String = "de",
    val theme: String = "light",
    val notificationsEnabled: Boolean = true
)

data class DayReview(
    val average: Double? = null,
    val count: Int = 0,
    val completedGoals: Int = 0
)

data class TimelineEntry(
    val time: String,
    val label: String?
)

data class PushNotification(
    val id: String,
    val title: String,
    val message: String,
    val type: String, // "reminder", "achievement", "daily_summary"
    val timestamp: LocalDateTime,
    val read: Boolean = false,
    val data: Map<String, String>? = null
)
