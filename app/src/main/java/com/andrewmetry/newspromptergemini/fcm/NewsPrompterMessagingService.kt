package com.andrewmetry.newspromptergemini.fcm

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
import com.andrewmetry.newspromptergemini.MainActivity
import com.andrewmetry.newspromptergemini.NewsPrompterApp
import com.andrewmetry.newspromptergemini.R
import com.andrewmetry.newspromptergemini.data.AssignmentItem
import com.andrewmetry.newspromptergemini.worker.FcmTokenSyncWorker
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NewsPrompterMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "breaking_assignments"
        const val CHANNEL_NAME = "Breaking Assignments"

        const val EXTRA_ASSIGNMENT_ID = "extra_assignment_id"
        const val EXTRA_HEADLINE = "extra_headline"
        const val EXTRA_SCRIPT = "extra_script"

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High-priority alerts when a new filming assignment arrives."
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmTokenSyncWorker.enqueue(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val assignmentId = data["assignment_id"]?.trim().orEmpty()
        val headline = data["headline"]?.trim()
            ?.ifBlank { message.notification?.title }
            ?: "New Filming Assignment"
        val script = data["script"]?.trim().orEmpty()

        val effectiveId = assignmentId.ifBlank { "push_${System.currentTimeMillis()}" }

        val app = applicationContext as? NewsPrompterApp
        if (app != null) {
            serviceScope.launch {
                app.localRepository.upsertAssignmentFromPush(
                    AssignmentItem(
                        id = effectiveId,
                        headline = headline,
                        script = script,
                        createdAt = "",
                        modifiedTimeMillis = System.currentTimeMillis()
                    )
                )
            }
        }

        showHeadsUpNotification(effectiveId, headline, script)
    }

    private fun showHeadsUpNotification(
        assignmentId: String,
        headline: String,
        script: String
    ) {
        ensureNotificationChannel(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ASSIGNMENT_ID, assignmentId)
            putExtra(EXTRA_HEADLINE, headline)
            putExtra(EXTRA_SCRIPT, script)
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            assignmentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Breaking Assignment — Film Now")
            .setContentText(headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(headline))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(assignmentId.hashCode(), notification)
        }
    }
}
