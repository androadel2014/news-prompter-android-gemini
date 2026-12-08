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
import com.andrewmetry.newspromptergemini.data.UploadStatus
import java.io.File
import java.util.concurrent.TimeUnit

class VideoUploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_RECORDING_ID = "recording_id"

        fun enqueue(context: Context, recordingId: String, replaceExisting: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = Data.Builder()
                .putString(KEY_RECORDING_ID, recordingId)
                .build()

            val request = OneTimeWorkRequestBuilder<VideoUploadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "upload_recording_$recordingId",
                if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID) ?: return Result.failure()
        val app = applicationContext as NewsPrompterApp
        val repo = app.localRepository
        val drive = app.driveApiClient

        val recording = repo.getRecordingById(recordingId) ?: return Result.success()
        if (recording.uploadStatus == UploadStatus.UPLOADED) return Result.success()

        if (GoogleAuthHelper.getSignedInAccount(applicationContext) == null) {
            repo.updateRecording(recordingId) {
                it.copy(
                    uploadStatus = UploadStatus.WAITING,
                    errorMessage = "Sign in to Google Drive to upload"
                )
            }
            return Result.retry()
        }

        val localFile = File(recording.localFilePath)
        if (!localFile.exists() || localFile.length() == 0L) {
            repo.updateRecording(recordingId) {
                it.copy(
                    uploadStatus = UploadStatus.FAILED,
                    errorMessage = "Video file not found on device"
                )
            }
            return Result.failure()
        }

        repo.updateRecording(recordingId) {
            it.copy(uploadStatus = UploadStatus.UPLOADING, errorMessage = null)
        }

        return try {
            val driveFileId = drive.uploadVideoResumable(
                file = localFile,
                remoteFileName = recording.fileName,
                existingSessionUri = recording.resumableSessionUri,
                onSessionCreated = { sessionUri ->
                    repo.updateRecording(recordingId) {
                        it.copy(resumableSessionUri = sessionUri)
                    }
                },
                onProgress = { pct ->
                    repo.updateRecording(recordingId) {
                        it.copy(
                            uploadStatus = UploadStatus.UPLOADING,
                            uploadProgressPercent = pct
                        )
                    }
                }
            )

            repo.updateRecording(recordingId) {
                it.copy(
                    uploadStatus = UploadStatus.UPLOADED,
                    uploadProgressPercent = 100,
                    driveFileId = driveFileId,
                    resumableSessionUri = null,
                    errorMessage = null
                )
            }

            if (!recording.assignmentDriveFileId.isNullOrBlank() &&
                !recording.assignmentDriveFileName.isNullOrBlank()
            ) {
                runCatching {
                    drive.markAssignmentFileDone(
                        driveFileId = recording.assignmentDriveFileId,
                        currentFileName = recording.assignmentDriveFileName
                    )
                }
            }
            if (!recording.assignmentId.isNullOrBlank()) {
                repo.markAssignmentDoneLocally(recording.assignmentId)
            }

            Result.success()
        } catch (e: Exception) {
            repo.updateRecording(recordingId) {
                it.copy(
                    uploadStatus = UploadStatus.WAITING,
                    errorMessage = e.message ?: "Connection interrupted"
                )
            }
            Result.retry()
        }
    }
}
