package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SurviveTimeApp
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SurviveTimeMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    if (token.isBlank()) return
    val authRepo = (applicationContext as? SurviveTimeApp)?.container?.authRepository ?: return
    serviceScope.launch {
      runCatching { authRepo.syncFcmToken(explicitToken = token) }
    }
  }

  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    super.onMessageReceived(remoteMessage)
    val data = remoteMessage.data
    val title = remoteMessage.notification?.title
      ?: data["title"]
      ?: "Room ID & Password Released"
    val roomId = data["room_id"]?.trim().orEmpty()
    val roomPassword = data["room_password"]?.trim().orEmpty()
    val body = remoteMessage.notification?.body
      ?: if (roomId.isNotEmpty() || roomPassword.isNotEmpty()) {
        "Room ID: ${roomId.ifBlank { "—" }} • Password: ${roomPassword.ifBlank { "—" }}"
      } else {
        data["body"] ?: "Open Survive Time to view your match room credentials."
      }

    showRoomNotification(
      context = applicationContext,
      title = title,
      body = body,
      notificationId = (data["tournament_id"] ?: title).hashCode(),
    )
  }

  companion object {
    const val CHANNEL_ID = "survive_time_room_alerts"
    private const val CHANNEL_NAME = "Room Alerts"
    private const val CHANNEL_DESCRIPTION = "Custom room ID and password notifications for joined tournaments."

    fun ensureNotificationChannel(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
          CHANNEL_ID,
          CHANNEL_NAME,
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = CHANNEL_DESCRIPTION
          enableVibration(true)
        }
        manager.createNotificationChannel(channel)
      }
    }

    fun showRoomNotification(
      context: Context,
      title: String,
      body: String,
      notificationId: Int,
    ) {
      ensureNotificationChannel(context)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
      ) {
        return
      }

      val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
      val pendingIntent = PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

      runCatching {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
      }
    }
  }
}
