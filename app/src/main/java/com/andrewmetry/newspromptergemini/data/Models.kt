package com.andrewmetry.newspromptergemini.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LocalScript(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class AssignmentJson(
    val id: String = "",
    val headline: String = "",
    val script: String = "",
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class AssignmentItem(
    val id: String,
    val headline: String,
    val script: String,
    val createdAt: String,
    val driveFileId: String = "",
    val driveFileName: String = "",
    val isDone: Boolean = false,
    val modifiedTimeMillis: Long = System.currentTimeMillis()
)

@Serializable
enum class UploadStatus {
    WAITING,
    UPLOADING,
    UPLOADED,
    FAILED
}

@Serializable
data class RecordingItem(
    val id: String,
    val fileName: String,
    val localFilePath: String,
    val scriptTitle: String,
    val assignmentId: String? = null,
    val assignmentDriveFileId: String? = null,
    val assignmentDriveFileName: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val durationSeconds: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val uploadStatus: UploadStatus = UploadStatus.WAITING,
    val uploadProgressPercent: Int = 0,
    val resumableSessionUri: String? = null,
    val driveFileId: String? = null,
    val errorMessage: String? = null
) {
    fun plainStatusLabel(): String = when (uploadStatus) {
        UploadStatus.WAITING -> "Waiting to upload"
        UploadStatus.UPLOADING -> if (uploadProgressPercent in 1..99) {
            "Uploading… $uploadProgressPercent%"
        } else {
            "Uploading…"
        }
        UploadStatus.UPLOADED -> "Uploaded"
        UploadStatus.FAILED -> "Waiting to upload (tap to retry)"
    }
}

enum class CameraLayout(val value: String, val label: String) {
    ABOVE("above", "Camera: Above script"),
    BELOW("below", "Camera: Below script");

    companion object {
        fun fromValue(v: String?): CameraLayout =
            entries.firstOrNull { it.value == v } ?: ABOVE
    }
}

data class PrompterSettings(
    val scrollSpeed: Int = DEFAULT_SPEED,
    val fontSize: Int = DEFAULT_FONT_SIZE,
    val mirrorMode: Boolean = false,
    val keepScreenAwake: Boolean = false,
    val cameraLayout: CameraLayout = CameraLayout.ABOVE,
    val cameraEnabled: Boolean = true,
    val useFrontCamera: Boolean = true,
    val onboardingComplete: Boolean = false,
    val driveRootFolderId: String? = null,
    val driveAssignmentsFolderId: String? = null,
    val driveRecordingsFolderId: String? = null
) {
    companion object {
        const val MIN_SPEED = 5
        const val MAX_SPEED = 220
        const val DEFAULT_SPEED = 38

        const val MIN_FONT_SIZE = 26
        const val MAX_FONT_SIZE = 80
        const val DEFAULT_FONT_SIZE = 44
    }
}

sealed class ActiveScriptSource {
    data class FromLocalScript(val script: LocalScript) : ActiveScriptSource()
    data class FromAssignment(val assignment: AssignmentItem) : ActiveScriptSource()

    val title: String
        get() = when (this) {
            is FromLocalScript -> script.title
            is FromAssignment -> assignment.headline
        }

    val body: String
        get() = when (this) {
            is FromLocalScript -> script.body
            is FromAssignment -> assignment.script
        }

    val assignmentIdOrNull: String?
        get() = (this as? FromAssignment)?.assignment?.id?.takeIf { it.isNotBlank() }

    val assignmentDriveFileIdOrNull: String?
        get() = (this as? FromAssignment)?.assignment?.driveFileId?.takeIf { it.isNotBlank() }

    val assignmentDriveFileNameOrNull: String?
        get() = (this as? FromAssignment)?.assignment?.driveFileName?.takeIf { it.isNotBlank() }
}
