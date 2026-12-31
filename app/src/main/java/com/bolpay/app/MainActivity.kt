package com.bolpay.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import com.bolpay.app.data.prefs.appearanceMode
import com.bolpay.app.data.prefs.reduceAnimations
import com.bolpay.app.data.prefs.themePalette
import com.bolpay.app.data.prefs.useDynamicColor
import com.bolpay.app.ui.screens.HomeUi
import com.bolpay.app.ui.theme.BolPayTheme

/**
 * Single Activity entry point. Extends FragmentActivity (with modern fragment-ktx 1.8.5)
 * so both BiometricPrompt and ActivityResultLauncher work cleanly with zero requestCode crashes.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val palette by remember { applicationContext.themePalette }.collectAsState(initial = "ocean")
            val mode by remember { applicationContext.appearanceMode }.collectAsState(initial = "system")
            val useDynamic by remember { applicationContext.useDynamicColor }.collectAsState(initial = false)
            val reduceAnim by remember { applicationContext.reduceAnimations }.collectAsState(initial = true)

            BolPayTheme(
                paletteId = palette,
                appearanceMode = mode,
                useDynamicColor = useDynamic,
                reduceAnimations = reduceAnim
            ) {
                HomeUi(
                    onOpenSettings = {
                        startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        )
                    },
                    onOpenBattery = {
                        startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:$packageName")
                            }
                        )
                    }
                )
            }
        }
    }
}
