package com.fokusflow.app.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.fokusflow.app.data.local.AuthTokenManager
import com.fokusflow.app.data.repository.NotificationsRepository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class NotificationManager(private val context: Context) : KoinComponent {
    private val authTokenManager: AuthTokenManager by inject()
    private val notificationsRepository: NotificationsRepository by inject()
    private val fcmMessaging = FirebaseMessaging.getInstance()
    
    /**
     * Initialisiere Push Notifications
     * - Fordere Benachrichtigungsberechtigung an (Android 13+)
     * - Registriere FCM Token beim Backend
     */
    suspend fun initialize() {
        try {
            // FCM Token abrufen
            val fcmToken = fcmMessaging.token.await()
            authTokenManager.saveFcmToken(fcmToken)
            
            // Token beim Backend registrieren
            notificationsRepository.registerFcmToken(fcmToken)
        } catch (e: Exception) {
            android.util.Log.e("NotificationManager", "Failed to initialize notifications", e)
        }
    }
    
    /**
     * Abonniere einen Topic für Broadcast-Benachrichtigungen
     */
    fun subscribeToTopic(topic: String) {
        fcmMessaging.subscribeToTopic(topic)
            .addOnSuccessListener {
                android.util.Log.d("NotificationManager", "Subscribed to topic: $topic")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("NotificationManager", "Failed to subscribe to topic: $topic", e)
            }
    }
    
    /**
     * Kündige Topic-Abonnement
     */
    fun unsubscribeFromTopic(topic: String) {
        fcmMessaging.unsubscribeFromTopic(topic)
            .addOnSuccessListener {
                android.util.Log.d("NotificationManager", "Unsubscribed from topic: $topic")
            }
    }
    
    /**
     * Prüfe, ob Benachrichtigungen aktiviert sind
     */
    fun areNotificationsEnabled(): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
