package com.andrewmetry.newspromptergemini.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "news_prompter_gemini_prefs"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val SCROLL_SPEED = intPreferencesKey("scroll_speed")
        val FONT_SIZE = intPreferencesKey("font_size")
        val MIRROR_MODE = booleanPreferencesKey("mirror_mode")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val CAMERA_LAYOUT = stringPreferencesKey("camera_layout")
        val CAMERA_ENABLED = booleanPreferencesKey("camera_enabled")
        val USE_FRONT_CAMERA = booleanPreferencesKey("use_front_camera")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val DRIVE_ROOT_ID = stringPreferencesKey("drive_root_folder_id")
        val DRIVE_ASSIGNMENTS_ID = stringPreferencesKey("drive_assignments_folder_id")
        val DRIVE_RECORDINGS_ID = stringPreferencesKey("drive_recordings_folder_id")
    }

    val settingsFlow: Flow<PrompterSettings> = context.settingsDataStore.data.map { prefs ->
        PrompterSettings(
            scrollSpeed = (prefs[Keys.SCROLL_SPEED] ?: PrompterSettings.DEFAULT_SPEED)
                .coerceIn(PrompterSettings.MIN_SPEED, PrompterSettings.MAX_SPEED),
            fontSize = (prefs[Keys.FONT_SIZE] ?: PrompterSettings.DEFAULT_FONT_SIZE)
                .coerceIn(PrompterSettings.MIN_FONT_SIZE, PrompterSettings.MAX_FONT_SIZE),
            mirrorMode = prefs[Keys.MIRROR_MODE] ?: false,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: false,
            cameraLayout = CameraLayout.fromValue(prefs[Keys.CAMERA_LAYOUT]),
            cameraEnabled = prefs[Keys.CAMERA_ENABLED] ?: true,
            useFrontCamera = prefs[Keys.USE_FRONT_CAMERA] ?: true,
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            driveRootFolderId = prefs[Keys.DRIVE_ROOT_ID],
            driveAssignmentsFolderId = prefs[Keys.DRIVE_ASSIGNMENTS_ID],
            driveRecordingsFolderId = prefs[Keys.DRIVE_RECORDINGS_ID]
        )
    }

    suspend fun getSnapshot(): PrompterSettings = settingsFlow.first()

    suspend fun setScrollSpeed(speed: Int) {
        val clamped = speed.coerceIn(PrompterSettings.MIN_SPEED, PrompterSettings.MAX_SPEED)
        context.settingsDataStore.edit { it[Keys.SCROLL_SPEED] = clamped }
    }

    suspend fun setFontSize(size: Int) {
        val clamped = size.coerceIn(PrompterSettings.MIN_FONT_SIZE, PrompterSettings.MAX_FONT_SIZE)
        context.settingsDataStore.edit { it[Keys.FONT_SIZE] = clamped }
    }

    suspend fun setMirrorMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MIRROR_MODE] = enabled }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setCameraLayout(layout: CameraLayout) {
        context.settingsDataStore.edit { it[Keys.CAMERA_LAYOUT] = layout.value }
    }

    suspend fun setCameraEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CAMERA_ENABLED] = enabled }
    }

    suspend fun setUseFrontCamera(front: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_FRONT_CAMERA] = front }
    }

    suspend fun setOnboardingComplete(done: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETE] = done }
    }

    suspend fun saveDriveFolders(rootId: String, assignmentsId: String, recordingsId: String) {
        context.settingsDataStore.edit {
            it[Keys.DRIVE_ROOT_ID] = rootId
            it[Keys.DRIVE_ASSIGNMENTS_ID] = assignmentsId
            it[Keys.DRIVE_RECORDINGS_ID] = recordingsId
        }
    }

    suspend fun clearDriveFolders() {
        context.settingsDataStore.edit {
            it.remove(Keys.DRIVE_ROOT_ID)
            it.remove(Keys.DRIVE_ASSIGNMENTS_ID)
            it.remove(Keys.DRIVE_RECORDINGS_ID)
        }
    }
}
