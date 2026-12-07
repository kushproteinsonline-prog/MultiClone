package com.multiclone.app

import android.app.Application
import com.multiclone.app.work.StatusWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MultiCloneApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StatusWorker.schedule(this)
    }
}
