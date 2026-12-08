package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.CrashHandlerRepository
import com.example.data.repository.LogRepository
import com.example.ui.navigation.AppNavGraph
import com.example.ui.screens.CrashFallbackScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeManager
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.ApkEditorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ApkEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        try {
            LogRepository.init(applicationContext)
            ThemeManager.init(applicationContext)
            enableEdgeToEdge()
        } catch (t: Throwable) {
            CrashHandlerRepository.reportNonFatalBoundaryError("Startup Error", t)
        }

        setContent {
            val themeMode by ThemeManager.themeMode.collectAsStateWithLifecycle()
            val activeCrash by CrashHandlerRepository.activeCrash.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            MyApplicationTheme(
                themeMode = themeMode,
                darkTheme = useDarkTheme
            ) {
                val crash = activeCrash
                if (crash != null) {
                    CrashFallbackScreen(
                        crashReport = crash,
                        onRecover = { CrashHandlerRepository.clearActiveCrash() }
                    )
                } else {
                    AppNavGraph(editorViewModel = viewModel)
                }
            }
        }
    }
}
