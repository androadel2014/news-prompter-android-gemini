package com.andrewmetry.newspromptergemini.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.andrewmetry.newspromptergemini.NewsPrompterApp
import com.andrewmetry.newspromptergemini.data.ActiveScriptSource
import com.andrewmetry.newspromptergemini.data.AssignmentItem
import com.andrewmetry.newspromptergemini.data.CameraLayout
import com.andrewmetry.newspromptergemini.data.GoogleAuthHelper
import com.andrewmetry.newspromptergemini.data.LocalScript
import com.andrewmetry.newspromptergemini.data.PrompterSettings
import com.andrewmetry.newspromptergemini.data.RecordingItem
import com.andrewmetry.newspromptergemini.data.UploadStatus
import com.andrewmetry.newspromptergemini.util.TextDirectionUtils
import com.andrewmetry.newspromptergemini.worker.FcmTokenSyncWorker
import com.andrewmetry.newspromptergemini.worker.VideoUploadWorker
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class AppTab(val label: String) {
    PROMPTER("Prompter"),
    ASSIGNMENTS("Assignments"),
    SCRIPTS("Scripts"),
    RECORDINGS("My Recordings")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NewsPrompterApp
    private val settingsStore = app.settingsStore
    private val localRepo = app.localRepository
    private val driveClient = app.driveApiClient

    val settings: StateFlow<PrompterSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PrompterSettings()
    )

    val scripts: StateFlow<List<LocalScript>> = localRepo.scripts
    val assignments: StateFlow<List<AssignmentItem>> = localRepo.assignments
    val recordings: StateFlow<List<RecordingItem>> = localRepo.recordings

    private val _selectedTab = MutableStateFlow(AppTab.PROMPTER)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _activeSource = MutableStateFlow<ActiveScriptSource?>(null)
    val activeSource: StateFlow<ActiveScriptSource?> = _activeSource.asStateFlow()

    private val _signedInEmail = MutableStateFlow<String?>(null)
    val signedInEmail: StateFlow<String?> = _signedInEmail.asStateFlow()

    private val _isSyncingDrive = MutableStateFlow(false)
    val isSyncingDrive: StateFlow<Boolean> = _isSyncingDrive.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            localRepo.loadAll()
            if (_activeSource.value == null) {
                val firstAssignment = localRepo.assignments.value.firstOrNull { !it.isDone }
                val firstScript = localRepo.scripts.value.firstOrNull()
                _activeSource.value = when {
                    firstAssignment != null -> ActiveScriptSource.FromAssignment(firstAssignment)
                    firstScript != null -> ActiveScriptSource.FromLocalScript(firstScript)
                    else -> null
                }
            }
            refreshAuthState()
            if (_signedInEmail.value != null) {
                syncFromDrive(silent = true)
                FcmTokenSyncWorker.enqueue(app)
                requeuePendingUploads()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatusBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun refreshAuthState() {
        val account = GoogleAuthHelper.getSignedInAccount(app)
        _signedInEmail.value = account?.email
    }

    fun handleGoogleSignInResult(data: Intent?) {
        viewModelScope.launch {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val account = task.getResult(ApiException::class.java)
                _signedInEmail.value = account?.email
                _statusBanner.value = "Signed in as ${account?.email}. Setting up Google Drive folders…"
                syncFromDrive(silent = false)
                FcmTokenSyncWorker.enqueue(app)
                requeuePendingUploads()
            } catch (e: Exception) {
                _statusBanner.value = "Google Sign-In failed: ${e.message ?: "Cancelled"}"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            GoogleAuthHelper.signOut(app)
            settingsStore.clearDriveFolders()
            _signedInEmail.value = null
            _statusBanner.value = "Signed out of Google Drive."
        }
    }

    fun syncFromDrive(silent: Boolean = false) {
        if (_signedInEmail.value == null) {
            if (!silent) _statusBanner.value = "Sign in with Google to sync assignments from Drive."
            return
        }
        viewModelScope.launch {
            _isSyncingDrive.value = true
            try {
                driveClient.ensureFolderStructure()
                val fetched = driveClient.fetchAssignments()
                localRepo.replaceAssignments(fetched)
                // If active source is an assignment whose script was empty (e.g. from push doorbell), refresh it
                val current = _activeSource.value
                if (current is ActiveScriptSource.FromAssignment) {
                    val updated = fetched.firstOrNull { it.id == current.assignment.id }
                    if (updated != null) {
                        _activeSource.value = ActiveScriptSource.FromAssignment(updated)
                    }
                }
                if (!silent) {
                    _statusBanner.value = "Synced ${fetched.size} assignment(s) from Google Drive."
                }
            } catch (e: Exception) {
                if (!silent) {
                    _statusBanner.value = "Drive sync paused: ${e.message ?: "Check internet connection"}"
                }
            } finally {
                _isSyncingDrive.value = false
            }
        }
    }

    fun openAssignmentFromPush(assignmentId: String, headline: String, script: String) {
        viewModelScope.launch {
            val existing = localRepo.assignments.value.firstOrNull { it.id == assignmentId }
            val resolved = if (existing != null && script.isBlank() && existing.script.isNotBlank()) {
                existing
            } else {
                AssignmentItem(
                    id = assignmentId,
                    headline = headline.ifBlank { existing?.headline ?: "Breaking Assignment" },
                    script = script.ifBlank { existing?.script ?: "" },
                    createdAt = existing?.createdAt.orEmpty(),
                    driveFileId = existing?.driveFileId.orEmpty(),
                    driveFileName = existing?.driveFileName.orEmpty(),
                    isDone = false,
                    modifiedTimeMillis = System.currentTimeMillis()
                )
            }
            localRepo.upsertAssignmentFromPush(resolved)
            _activeSource.value = ActiveScriptSource.FromAssignment(resolved)
            _selectedTab.value = AppTab.PROMPTER

            // Also sync from Drive to pull full script if push was a lightweight doorbell
            if (_signedInEmail.value != null) {
                syncFromDrive(silent = true)
            }
        }
    }

    fun selectLocalScript(script: LocalScript) {
        _activeSource.value = ActiveScriptSource.FromLocalScript(script)
        _selectedTab.value = AppTab.PROMPTER
    }

    fun selectAssignment(assignment: AssignmentItem) {
        _activeSource.value = ActiveScriptSource.FromAssignment(assignment)
        _selectedTab.value = AppTab.PROMPTER
    }

    fun saveScript(id: String?, title: String, body: String, openInPrompter: Boolean = false) {
        viewModelScope.launch {
            val saved = localRepo.upsertScript(id, title, body)
            val current = _activeSource.value
            if (openInPrompter || (current is ActiveScriptSource.FromLocalScript && current.script.id == saved.id)) {
                _activeSource.value = ActiveScriptSource.FromLocalScript(saved)
            }
            if (openInPrompter) {
                _selectedTab.value = AppTab.PROMPTER
            }
        }
    }

    fun deleteScript(id: String) {
        viewModelScope.launch {
            localRepo.deleteScript(id)
            val current = _activeSource.value
            if (current is ActiveScriptSource.FromLocalScript && current.script.id == id) {
                val next = localRepo.scripts.value.firstOrNull()
                _activeSource.value = next?.let { ActiveScriptSource.FromLocalScript(it) }
            }
        }
    }

    // Settings mutations
    fun setScrollSpeed(speed: Int) {
        viewModelScope.launch { settingsStore.setScrollSpeed(speed) }
    }

    fun stepScrollSpeed(delta: Int) {
        val current = settings.value.scrollSpeed
        setScrollSpeed(current + delta)
    }

    fun setFontSize(size: Int) {
        viewModelScope.launch { settingsStore.setFontSize(size) }
    }

    fun stepFontSize(delta: Int) {
        val current = settings.value.fontSize
        setFontSize(current + delta)
    }

    fun setMirrorMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setMirrorMode(enabled) }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setKeepScreenAwake(enabled) }
    }

    fun toggleCameraLayout() {
        val next = if (settings.value.cameraLayout == CameraLayout.ABOVE) {
            CameraLayout.BELOW
        } else {
            CameraLayout.ABOVE
        }
        viewModelScope.launch { settingsStore.setCameraLayout(next) }
    }

    fun setCameraEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setCameraEnabled(enabled) }
    }

    fun toggleCameraLens() {
        val next = !settings.value.useFrontCamera
        viewModelScope.launch { settingsStore.setUseFrontCamera(next) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsStore.setOnboardingComplete(true) }
    }

    // Recording creation & WorkManager upload queuing
    fun prepareRecordingOutputFile(): Pair<File, String> {
        val active = _activeSource.value
        val prefix = active?.assignmentIdOrNull
            ?.replace(Regex("[^A-Za-z0-9_-]"), "_")
            ?.takeIf { it.isNotBlank() }
            ?: "free"
        val timestamp = TextDirectionUtils.formatFileTimestamp()
        val fileName = "${prefix}__${timestamp}.mp4"
        val file = File(localRepo.recordingsDir, fileName)
        return file to fileName
    }

    fun onRecordingFinished(file: File, fileName: String, durationSeconds: Long) {
        viewModelScope.launch {
            val active = _activeSource.value
            val recId = UUID.randomUUID().toString()
            val item = RecordingItem(
                id = recId,
                fileName = fileName,
                localFilePath = file.absolutePath,
                scriptTitle = active?.title ?: "Free Recording",
                assignmentId = active?.assignmentIdOrNull,
                assignmentDriveFileId = active?.assignmentDriveFileIdOrNull,
                assignmentDriveFileName = active?.assignmentDriveFileNameOrNull,
                createdAtMillis = System.currentTimeMillis(),
                durationSeconds = durationSeconds,
                fileSizeBytes = file.length(),
                uploadStatus = UploadStatus.WAITING
            )
            localRepo.addRecording(item)
            VideoUploadWorker.enqueue(app, recId)
            _statusBanner.value = "Video saved! Uploading \"$fileName\" to Google Drive…"
        }
    }

    fun retryUpload(recordingId: String) {
        viewModelScope.launch {
            localRepo.updateRecording(recordingId) {
                it.copy(uploadStatus = UploadStatus.WAITING, errorMessage = null)
            }
            VideoUploadWorker.enqueue(app, recordingId, replaceExisting = true)
            _statusBanner.value = "Queued upload to Google Drive."
        }
    }

    fun deleteRecording(recordingId: String) {
        viewModelScope.launch {
            localRepo.deleteRecording(recordingId)
        }
    }

    private fun requeuePendingUploads() {
        localRepo.recordings.value
            .filter { it.uploadStatus != UploadStatus.UPLOADED }
            .forEach { VideoUploadWorker.enqueue(app, it.id) }
    }
}
