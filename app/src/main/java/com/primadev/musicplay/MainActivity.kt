package com.primadev.musicplay

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.primadev.musicplay.playback.MusicPlaybackService
import com.primadev.musicplay.ui.MusicPlayApp
import com.primadev.musicplay.ui.theme.MusicPlayTheme

class MainActivity : ComponentActivity() {

    private var openNowPlayingSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Awal transparan mutlak sebelum setContent
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)

        // Pastikan Android 10+ (API 29+) tidak menambahkan scrim pada 3-button nav
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        if (savedInstanceState == null) {
            handleNotificationIntent(intent)
        }

        setContent {
            val isDark = isSystemInDarkTheme()

            // Sinkronisasi warna ikon status bar & tombol navigasi mengikuti tema
            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(scrim = AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        scrim = AndroidColor.TRANSPARENT,
                        darkScrim = AndroidColor.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            MusicPlayTheme(darkTheme = isDark) {
                MusicPlayApp(openNowPlayingSignal = openNowPlayingSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(MusicPlaybackService.EXTRA_OPEN_NOW_PLAYING, false) == true) {
            incoming.removeExtra(MusicPlaybackService.EXTRA_OPEN_NOW_PLAYING)
            openNowPlayingSignal++
        }
    }
}
