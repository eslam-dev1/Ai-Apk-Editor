package com.example

import android.app.Application
import com.example.data.model.LogLevel
import com.example.data.repository.CrashHandlerRepository
import com.example.data.repository.LogRepository
import com.example.ui.theme.ThemeManager

class AiApkEditorApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            LogRepository.init(this)
            ThemeManager.init(this)
            CrashHandlerRepository.install(this)
            LogRepository.log("AI APK Editor started.", LogLevel.INFO)
        } catch (t: Throwable) {
            CrashHandlerRepository.reportNonFatalBoundaryError("Application Initialization Error", t)
        }
    }
}
