package com.andrewmetry.newspromptergemini.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DriveFolderIds(
    val rootId: String,
    val assignmentsId: String,
    val recordingsId: String
)

class DriveApiClient(
    private val context: Context,
    private val settingsStore: SettingsStore
) {

    companion object {
        const val ROOT_FOLDER_NAME = "News Prompter"
        const val ASSIGNMENTS_FOLDER_NAME = "Assignments"
        const val RECORDINGS_FOLDER_NAME = "Recordings"
        const val FCM_TOKEN_FILE_NAME = "fcm-token-gemini.txt"

        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val CHUNK_SIZE_BYTES = 2 * 1024 * 1024 // 2 MB chunks (multiple of 256 KB)
    }

    private val jsonParser = Json {
        ignoreUnknownKeys = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    private suspend fun requireToken(): String {
        return GoogleAuthHelper.getAccessToken(context)
            ?: throw IllegalStateException("Not signed in to Google Drive")
    }

    suspend fun ensureFolderStructure(forceRefresh: Boolean = false): DriveFolderIds =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                val cached = settingsStore.getSnapshot()
                if (!cached.driveRootFolderId.isNullOrBlank() &&
                    !cached.driveAssignmentsFolderId.isNullOrBlank() &&
                    !cached.driveRecordingsFolderId.isNullOrBlank()
                ) {
                    return@withContext DriveFolderIds(
                        rootId = cached.driveRootFolderId,
                        assignmentsId = cached.driveAssignmentsFolderId,
                        recordingsId = cached.driveRecordingsFolderId
                    )
                }
            }

            val token = requireToken()
            val rootId = findOrCreateFolder(token, ROOT_FOLDER_NAME, parentId = null)
            val assignmentsId = findOrCreateFolder(token, ASSIGNMENTS_FOLDER_NAME, parentId = rootId)
            val recordingsId = findOrCreateFolder(token, RECORDINGS_FOLDER_NAME, parentId = rootId)

            settingsStore.saveDriveFolders(rootId, assignmentsId, recordingsId)
            DriveFolderIds(rootId, assignmentsId, recordingsId)
        }

    private fun findOrCreateFolder(token: String, name: String, parentId: String?): String {
        val escaped = name.replace("'", "\\'")
        val parentClause = if (parentId != null) " and '$parentId' in parents" else " and 'root' in parents"
        val q = "mimeType='$FOLDER_MIME' and name='$escaped' and trashed=false$parentClause"
        val encodedQ = URLEncoder.encode(q, "UTF-8")

        val searchReq = Request.Builder()
            .url("$DRIVE_API_BASE/files?q=$encodedQ&fields=files(id,name)&pageSize=1")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        httpClient.newCall(searchReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Drive folder lookup failed (${resp.code}): $bodyStr")
            }
            val files = JSONObject(bodyStr).optJSONArray("files")
            if (files != null && files.length() > 0) {
                return files.getJSONObject(0).getString("id")
            }
        }

        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", FOLDER_MIME)
            if (parentId != null) {
                put("parents", JSONArray().put(parentId))
            }
        }

        val createReq = Request.Builder()
            .url("$DRIVE_API_BASE/files?fields=id")
            .header("Authorization", "Bearer $token")
            .post(metadata.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(createReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Drive folder creation failed (${resp.code}): $bodyStr")
            }
            return JSONObject(bodyStr).getString("id")
        }
    }

    suspend fun syncFcmToken(fcmToken: String) = withContext(Dispatchers.IO) {
        if (fcmToken.isBlank()) return@withContext
        val folders = ensureFolderStructure()
        val token = requireToken()

        val q = "name='$FCM_TOKEN_FILE_NAME' and '${folders.rootId}' in parents and trashed=false"
        val encodedQ = URLEncoder.encode(q, "UTF-8")

        var existingFileId: String? = null
        val findReq = Request.Builder()
            .url("$DRIVE_API_BASE/files?q=$encodedQ&fields=files(id)&pageSize=1")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        httpClient.newCall(findReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
                if (files != null && files.length() > 0) {
                    existingFileId = files.getJSONObject(0).getString("id")
                }
            }
        }

        if (existingFileId != null) {
            val updateReq = Request.Builder()
                .url("$DRIVE_UPLOAD_BASE/files/$existingFileId?uploadType=media")
                .header("Authorization", "Bearer $token")
                .patch(fcmToken.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(updateReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Failed to overwrite $FCM_TOKEN_FILE_NAME (${resp.code})")
                }
            }
        } else {
            val boundary = "np_fcm_boundary_${System.currentTimeMillis()}"
            val metadataJson = JSONObject().apply {
                put("name", FCM_TOKEN_FILE_NAME)
                put("mimeType", "text/plain")
                put("parents", JSONArray().put(folders.rootId))
            }.toString()

            val multipartBody = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson)
                append("\r\n--$boundary\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
                append(fcmToken)
                append("\r\n--$boundary--")
            }

            val createReq = Request.Builder()
                .url("$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id")
                .header("Authorization", "Bearer $token")
                .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                .build()

            httpClient.newCall(createReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Failed to create $FCM_TOKEN_FILE_NAME (${resp.code})")
                }
            }
        }
    }

    suspend fun fetchAssignments(): List<AssignmentItem> = withContext(Dispatchers.IO) {
        val folders = ensureFolderStructure()
        val token = requireToken()

        val q = "'${folders.assignmentsId}' in parents and trashed=false and mimeType!='application/vnd.google-apps.folder'"
        val encodedQ = URLEncoder.encode(q, "UTF-8")
        val url = "$DRIVE_API_BASE/files?q=$encodedQ&orderBy=modifiedTime%20desc&fields=files(id,name,modifiedTime)&pageSize=100"

        val listReq = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        val filesList = mutableListOf<Triple<String, String, Long>>()
        httpClient.newCall(listReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Failed to list assignments (${resp.code}): $bodyStr")
            }
            val arr = JSONObject(bodyStr).optJSONArray("files") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.getString("id")
                val name = obj.getString("name")
                val modTime = parseRfc3339Millis(obj.optString("modifiedTime"))
                if (name.endsWith(".json", ignoreCase = true)) {
                    filesList.add(Triple(id, name, modTime))
                }
            }
        }

        val results = mutableListOf<AssignmentItem>()
        for ((fileId, fileName, modTimeMillis) in filesList) {
            val contentReq = Request.Builder()
                .url("$DRIVE_API_BASE/files/$fileId?alt=media")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            runCatching {
                httpClient.newCall(contentReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val raw = resp.body?.string().orEmpty()
                    val parsed = jsonParser.decodeFromString<AssignmentJson>(raw)
                    val isDone = fileName.startsWith("DONE_", ignoreCase = false)
                    val effectiveId = parsed.id.ifBlank {
                        fileName.removePrefix("DONE_").removeSuffix(".json")
                    }
                    val createdMillis = parseRfc3339Millis(parsed.createdAt).takeIf { it > 0L } ?: modTimeMillis
                    results.add(
                        AssignmentItem(
                            id = effectiveId,
                            headline = parsed.headline.ifBlank { fileName.removeSuffix(".json") },
                            script = parsed.script,
                            createdAt = parsed.createdAt,
                            driveFileId = fileId,
                            driveFileName = fileName,
                            isDone = isDone,
                            modifiedTimeMillis = createdMillis
                        )
                    )
                }
            }
        }

        results.sortedWith(
            compareBy<AssignmentItem> { it.isDone }
                .thenByDescending { it.modifiedTimeMillis }
        )
    }

    suspend fun markAssignmentFileDone(driveFileId: String, currentFileName: String) =
        withContext(Dispatchers.IO) {
            if (driveFileId.isBlank()) return@withContext
            if (currentFileName.startsWith("DONE_")) return@withContext

            val token = requireToken()
            val newName = "DONE_$currentFileName"
            val body = JSONObject().put("name", newName).toString()

            val req = Request.Builder()
                .url("$DRIVE_API_BASE/files/$driveFileId")
                .header("Authorization", "Bearer $token")
                .patch(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Failed to rename assignment to $newName (${resp.code})")
                }
            }
        }

    suspend fun uploadVideoResumable(
        file: File,
        remoteFileName: String,
        existingSessionUri: String?,
        onSessionCreated: suspend (String) -> Unit,
        onProgress: suspend (Int) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            throw IllegalStateException("Recording file is missing or empty")
        }

        val folders = ensureFolderStructure()
        val token = requireToken()
        val totalBytes = file.length()

        var sessionUri = existingSessionUri
        var uploadedOffset = 0L

        if (!sessionUri.isNullOrBlank()) {
            val probeReq = Request.Builder()
                .url(sessionUri)
                .header("Authorization", "Bearer $token")
                .header("Content-Length", "0")
                .header("Content-Range", "bytes */$totalBytes")
                .put(ByteArray(0).toRequestBody(null))
                .build()

            runCatching {
                httpClient.newCall(probeReq).execute().use { resp ->
                    when (resp.code) {
                        200, 201 -> {
                            val id = JSONObject(resp.body?.string().orEmpty()).optString("id")
                            if (id.isNotBlank()) {
                                onProgress(100)
                                return@withContext id
                            }
                        }
                        308 -> {
                            val range = resp.header("Range")
                            if (range != null && range.contains("-")) {
                                uploadedOffset = range.substringAfter("-").toLongOrNull()?.plus(1L) ?: 0L
                            }
                        }
                        else -> {
                            sessionUri = null
                            uploadedOffset = 0L
                        }
                    }
                }
            }.onFailure {
                sessionUri = null
                uploadedOffset = 0L
            }
        }

        if (sessionUri.isNullOrBlank()) {
            val metadata = JSONObject().apply {
                put("name", remoteFileName)
                put("mimeType", "video/mp4")
                put("parents", JSONArray().put(folders.recordingsId))
            }.toString()

            val initReq = Request.Builder()
                .url("$DRIVE_UPLOAD_BASE/files?uploadType=resumable&fields=id")
                .header("Authorization", "Bearer $token")
                .header("X-Upload-Content-Type", "video/mp4")
                .header("X-Upload-Content-Length", totalBytes.toString())
                .post(metadata.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Could not start resumable upload (${resp.code})")
                }
                sessionUri = resp.header("Location")
                    ?: throw IllegalStateException("Drive did not return resumable upload URI")
                onSessionCreated(sessionUri!!)
            }
        }

        val activeUri = sessionUri!!
        var uploadedDriveId: String? = null

        RandomAccessFile(file, "r").use { raf ->
            val buffer = ByteArray(CHUNK_SIZE_BYTES)
            while (uploadedOffset < totalBytes) {
                raf.seek(uploadedOffset)
                val remaining = totalBytes - uploadedOffset
                val toRead = minOf(CHUNK_SIZE_BYTES.toLong(), remaining).toInt()
                raf.readFully(buffer, 0, toRead)

                val rangeEnd = uploadedOffset + toRead - 1
                val chunkReq = Request.Builder()
                    .url(activeUri)
                    .header("Authorization", "Bearer $token")
                    .header("Content-Range", "bytes $uploadedOffset-$rangeEnd/$totalBytes")
                    .put(buffer.toRequestBody("video/mp4".toMediaType(), 0, toRead))
                    .build()

                httpClient.newCall(chunkReq).execute().use { resp ->
                    when (resp.code) {
                        200, 201 -> {
                            uploadedDriveId = JSONObject(resp.body?.string().orEmpty()).optString("id")
                            uploadedOffset = totalBytes
                            onProgress(100)
                        }
                        308 -> {
                            val range = resp.header("Range")
                            uploadedOffset = if (range != null && range.contains("-")) {
                                range.substringAfter("-").toLongOrNull()?.plus(1L) ?: (rangeEnd + 1)
                            } else {
                                rangeEnd + 1
                            }
                            val pct = ((uploadedOffset * 100) / totalBytes).toInt().coerceIn(1, 99)
                            onProgress(pct)
                        }
                        else -> {
                            throw IllegalStateException("Upload interrupted (${resp.code})")
                        }
                    }
                }
            }
        }

        uploadedDriveId ?: throw IllegalStateException("Upload finished without Drive file ID")
    }

    private fun parseRfc3339Millis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (p in patterns) {
            runCatching {
                val sdf = SimpleDateFormat(p, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                return sdf.parse(iso)?.time ?: 0L
            }
        }
        return 0L
    }
}
