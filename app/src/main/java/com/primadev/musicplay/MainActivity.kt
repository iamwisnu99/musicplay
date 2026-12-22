package com.primadev.musicplay

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import com.primadev.musicplay.ui.MusicPlayApp
import com.primadev.musicplay.ui.theme.MusicPlayTheme

class MainActivity : ComponentActivity() {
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
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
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
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            MusicPlayTheme(darkTheme = isDark) {
                MusicPlayApp()
            }
        }
    }
}
