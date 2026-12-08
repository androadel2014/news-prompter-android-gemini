package com.andrewmetry.newspromptergemini.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.andrewmetry.newspromptergemini.NewsPrompterApp
import com.andrewmetry.newspromptergemini.data.GoogleAuthHelper
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class FcmTokenSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val KEY_FCM_TOKEN = "fcm_token"

        fun enqueue(context: Context, token: String? = null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = Data.Builder().apply {
                if (!token.isNullOrBlank()) putString(KEY_FCM_TOKEN, token)
            }.build()

            val request = OneTimeWorkRequestBuilder<FcmTokenSyncWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync_fcm_token_gemini",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        if (GoogleAuthHelper.getSignedInAccount(applicationContext) == null) {
            return Result.success()
        }

        val token = inputData.getString(KEY_FCM_TOKEN)?.takeIf { it.isNotBlank() }
            ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
            ?: return Result.retry()

        val app = applicationContext as NewsPrompterApp
        return try {
            app.driveApiClient.syncFcmToken(token)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
