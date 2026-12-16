// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.myonionfamily.model.AppTheme
import org.myonionfamily.model.RelayIdentity
import org.myonionfamily.monitor.RELAY_EXTRA
import org.myonionfamily.monitor.inLanguage
import org.myonionfamily.ui.*

class MainActivity : ComponentActivity() {
    private lateinit var model: HomeViewModel
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model = ViewModelProvider(this)[HomeViewModel::class.java]
        val selected = intent.getStringExtra(RELAY_EXTRA)?.let(RelayIdentity::fingerprint)
        setContent {
            val preferences by model.preferences.collectAsStateWithLifecycle()
            val configuration = LocalConfiguration.current
            val localized = remember(preferences.value.language, configuration) { this.inLanguage(preferences.value.language) }
            val dark = when (preferences.value.theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme(); AppTheme.LIGHT -> false; AppTheme.DARK -> true
            }
            SideEffect { WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark
            } }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides this, LocalActivity provides this, LocalContext provides localized, LocalConfiguration provides localized.resources.configuration,
                LocalHapticsEnabled provides preferences.value.haptics,
                LocalLayoutDirection provides if (localized.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL)
                    LayoutDirection.Rtl else LayoutDirection.Ltr) {
                MyOnionFamilyTheme(darkTheme = dark) { HomeScreen(model, initialRelay = selected) }
            }
        }
    }
    override fun onStart() { super.onStart(); if (::model.isInitialized) model.onForeground() }
}
