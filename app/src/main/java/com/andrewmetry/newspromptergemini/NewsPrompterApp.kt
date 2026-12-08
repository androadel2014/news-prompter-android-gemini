package com.andrewmetry.newspromptergemini

import android.app.Application
import com.andrewmetry.newspromptergemini.data.DriveApiClient
import com.andrewmetry.newspromptergemini.data.LocalRepository
import com.andrewmetry.newspromptergemini.data.SettingsStore
import com.andrewmetry.newspromptergemini.fcm.NewsPrompterMessagingService

class NewsPrompterApp : Application() {

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var localRepository: LocalRepository
        private set

    lateinit var driveApiClient: DriveApiClient
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        localRepository = LocalRepository(this)
        driveApiClient = DriveApiClient(this, settingsStore)
        NewsPrompterMessagingService.ensureNotificationChannel(this)
    }
}
