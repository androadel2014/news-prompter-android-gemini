package com.andrewmetry.newspromptergemini.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class LocalRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val mutex = Mutex()

    private val scriptsFile: File get() = File(context.filesDir, "local_scripts.json")
    private val assignmentsFile: File get() = File(context.filesDir, "cached_assignments.json")
    private val recordingsFile: File get() = File(context.filesDir, "recordings_index.json")

    val recordingsDir: File
        get() = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }

    private val _scripts = MutableStateFlow<List<LocalScript>>(emptyList())
    val scripts: StateFlow<List<LocalScript>> = _scripts.asStateFlow()

    private val _assignments = MutableStateFlow<List<AssignmentItem>>(emptyList())
    val assignments: StateFlow<List<AssignmentItem>> = _assignments.asStateFlow()

    private val _recordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    suspend fun loadAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val loadedScripts = readJsonList<LocalScript>(scriptsFile)
            if (loadedScripts.isEmpty() && !scriptsFile.exists()) {
                val starter = defaultStarterScripts()
                writeJsonList(scriptsFile, starter)
                _scripts.value = starter
            } else {
                _scripts.value = loadedScripts.sortedByDescending { it.updatedAt }
            }

            _assignments.value = readJsonList<AssignmentItem>(assignmentsFile)
                .sortedWith(
                    compareBy<AssignmentItem> { it.isDone }
                        .thenByDescending { it.modifiedTimeMillis }
                )

            _recordings.value = readJsonList<RecordingItem>(recordingsFile)
                .sortedByDescending { it.createdAtMillis }
        }
    }

    suspend fun upsertScript(id: String?, title: String, body: String): LocalScript =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val list = readJsonList<LocalScript>(scriptsFile).toMutableList()
                val script = LocalScript(
                    id = id ?: UUID.randomUUID().toString(),
                    title = title.trim().ifEmpty { "Untitled Script" },
                    body = body.trim(),
                    updatedAt = System.currentTimeMillis()
                )
                val idx = list.indexOfFirst { it.id == script.id }
                if (idx >= 0) list[idx] = script else list.add(0, script)
                val sorted = list.sortedByDescending { it.updatedAt }
                writeJsonList(scriptsFile, sorted)
                _scripts.value = sorted
                script
            }
        }

    suspend fun deleteScript(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = readJsonList<LocalScript>(scriptsFile).filterNot { it.id == id }
            writeJsonList(scriptsFile, updated)
            _scripts.value = updated
        }
    }

    suspend fun replaceAssignments(items: List<AssignmentItem>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val sorted = items.sortedWith(
                compareBy<AssignmentItem> { it.isDone }
                    .thenByDescending { it.modifiedTimeMillis }
            )
            writeJsonList(assignmentsFile, sorted)
            _assignments.value = sorted
        }
    }

    suspend fun upsertAssignmentFromPush(item: AssignmentItem) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = readJsonList<AssignmentItem>(assignmentsFile).toMutableList()
            val idx = list.indexOfFirst { it.id == item.id }
            if (idx >= 0) {
                val existing = list[idx]
                list[idx] = existing.copy(
                    headline = item.headline.ifBlank { existing.headline },
                    script = item.script.ifBlank { existing.script },
                    modifiedTimeMillis = System.currentTimeMillis()
                )
            } else {
                list.add(0, item)
            }
            val sorted = list.sortedWith(
                compareBy<AssignmentItem> { it.isDone }
                    .thenByDescending { it.modifiedTimeMillis }
            )
            writeJsonList(assignmentsFile, sorted)
            _assignments.value = sorted
        }
    }

    suspend fun markAssignmentDoneLocally(assignmentId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = readJsonList<AssignmentItem>(assignmentsFile).map { item ->
                if (item.id == assignmentId) item.copy(isDone = true) else item
            }
            val sorted = list.sortedWith(
                compareBy<AssignmentItem> { it.isDone }
                    .thenByDescending { it.modifiedTimeMillis }
            )
            writeJsonList(assignmentsFile, sorted)
            _assignments.value = sorted
        }
    }

    suspend fun addRecording(item: RecordingItem) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = readJsonList<RecordingItem>(recordingsFile).toMutableList()
            list.add(0, item)
            val sorted = list.sortedByDescending { it.createdAtMillis }
            writeJsonList(recordingsFile, sorted)
            _recordings.value = sorted
        }
    }

    suspend fun updateRecording(
        recordingId: String,
        transform: (RecordingItem) -> RecordingItem
    ): RecordingItem? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = readJsonList<RecordingItem>(recordingsFile).toMutableList()
            val idx = list.indexOfFirst { it.id == recordingId }
            if (idx < 0) return@withLock null
            val updated = transform(list[idx])
            list[idx] = updated
            writeJsonList(recordingsFile, list)
            _recordings.value = list.sortedByDescending { it.createdAtMillis }
            updated
        }
    }

    suspend fun getRecordingById(recordingId: String): RecordingItem? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readJsonList<RecordingItem>(recordingsFile).firstOrNull { it.id == recordingId }
        }
    }

    suspend fun deleteRecording(recordingId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = readJsonList<RecordingItem>(recordingsFile).toMutableList()
            val target = list.firstOrNull { it.id == recordingId }
            if (target != null) {
                runCatching { File(target.localFilePath).delete() }
            }
            val updated = list.filterNot { it.id == recordingId }
            writeJsonList(recordingsFile, updated)
            _recordings.value = updated
        }
    }

    private inline fun <reified T> readJsonList(file: File): List<T> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<T>>(raw)
        }.getOrElse { emptyList() }
    }

    private inline fun <reified T> writeJsonList(file: File, items: List<T>) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(items), Charsets.UTF_8)
        tmp.renameTo(file)
    }

    private fun defaultStarterScripts(): List<LocalScript> = listOf(
        LocalScript(
            id = "starter-arabic-1",
            title = "نشرة أخبار تجريبية (عربي)",
            body = """
                أهلاً بكم في تغطية إخبارية عاجلة، نتابع فيها أبرز التطورات المتسارعة خلال الساعات الأخيرة.

                الخط الذهبي أمامك يحدد مكان القراءة المثالي قريباً من عدسة الكاميرا لتبدو نظرتك طبيعية ومباشرة للجمهور.

                يمكنك تعديل سرعة التمرير بمقدار درجة واحدة في كل ضغطة، أو الضغط على أي فقرة للانتقال إليها فوراً أثناء التصوير.

                عند الانتهاء من تسجيل الفيديو، سيتم رفعه تلقائياً إلى مجلد التسجيلات على جوجل درايف حتى لو انقطع الاتصال مؤقتاً.
            """.trimIndent(),
            updatedAt = System.currentTimeMillis()
        ),
        LocalScript(
            id = "starter-english-1",
            title = "Sample Breaking News Intro (EN)",
            body = """
                Welcome back to the channel — we have breaking news developing right now, and here is what you need to know in the next sixty seconds.

                Keep your eyes right on the gold reading guide near the camera lens so every line feels natural and direct.

                Tap any paragraph to jump right to it, or adjust scroll speed by exact single-step increments while filming.
            """.trimIndent(),
            updatedAt = System.currentTimeMillis() - 1000L
        )
    )
}
