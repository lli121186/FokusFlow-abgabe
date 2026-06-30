package com.fokusflow.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.fokusflow.app.MainActivity
import com.fokusflow.app.data.repository.NotificationsRepository
import org.koin.android.ext.android.inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.logging.Logger
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

class FokusFlowMessagingService : FirebaseMessagingService() {
    private val notificationsRepository: NotificationsRepository by inject()
    private val logger = Logger.getLogger(FokusFlowMessagingService::class.java.name)
    
    companion object {
        const val CHANNEL_ID = "fokusflow_notifications"
        const val CHANNEL_NAME = "FokusFlow Benachrichtigungen"
        const val IMPORTANT_CHANNEL_ID = "fokusflow_important"
        const val IMPORTANT_CHANNEL_NAME = "FokusFlow Wichtige Benachrichtigungen"
    }
    
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        logger.info("New FCM Token: $token")
        
        // Token zum Backend senden
        try {
            // Dies sollte im Hintergrund ausgeführt werden
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    notificationsRepository.registerFcmToken(token)
                } catch (e: Exception) {
                    logger.warning("Failed to register FCM token (inner): ${'$'}{e.message}")
                }
            }
        } catch (e: Exception) {
            logger.warning("Failed to register FCM token: ${'$'}{e.message}")
        }
    }
    
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        
        logger.info("Message received from: ${remoteMessage.from}")
        
        // Notification-Daten verarbeiten
        remoteMessage.notification?.let {
            handleNotification(
                title = it.title ?: "FokusFlow",
                message = it.body ?: "",
                data = remoteMessage.data
            )
        }
        
        // Falls nur Daten ohne Notification
        if (remoteMessage.data.isNotEmpty() && remoteMessage.notification == null) {
            handleDataMessage(remoteMessage.data)
        }
    }
    
    private fun handleNotification(title: String, message: String, data: Map<String, String>) {
        val notificationType = data["type"] ?: "general"
        val channelId = if (notificationType in listOf("goal_achieved", "reminder")) {
            IMPORTANT_CHANNEL_ID
        } else {
            CHANNEL_ID
        }
        
        createNotificationChannel(channelId)
        
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtras(data.toBundle())
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                if (channelId == IMPORTANT_CHANNEL_ID)
                    NotificationCompat.PRIORITY_HIGH
                else
                    NotificationCompat.PRIORITY_DEFAULT
            )
        
        // Icon basierend auf Notification-Typ
        when (notificationType) {
            "goal_achieved" -> builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            "reminder" -> builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            "daily_summary" -> builder.setSmallIcon(android.R.drawable.ic_menu_view)
        }
        
        val notificationId = data["notification_id"]?.hashCode() ?: System.currentTimeMillis().toInt()
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            NotificationManagerCompat.from(this).notify(notificationId, builder.build())
        } else {
            logger.info("Post notifications permission not granted; skipping notify")
        }
    }
    
    private fun handleDataMessage(data: Map<String, String>) {
        val title = data["title"] ?: "FokusFlow"
        val message = data["message"] ?: "Neue Nachricht"
        
        handleNotification(title, message, data)
    }
    
    private fun createNotificationChannel(channelId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = if (channelId == IMPORTANT_CHANNEL_ID) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }
            
            val channel = NotificationChannel(
                channelId,
                if (channelId == IMPORTANT_CHANNEL_ID) IMPORTANT_CHANNEL_NAME else CHANNEL_NAME,
                importance
            ).apply {
                description = "FokusFlow Benachrichtigungen"
                enableVibration(true)
                enableLights(true)
            }
            
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}

// Extension zur Konvertierung von Map zu Bundle
private fun Map<String, String>.toBundle() = android.os.Bundle().apply {
    forEach { (k, v) -> putString(k, v) }
}
