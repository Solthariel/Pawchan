package com.solthariel.pawchan

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.initializer
import com.solthariel.pawchan.core.ui.LocalInterfaceScale
import com.solthariel.pawchan.locale.PawchanLocales
import com.solthariel.pawchan.navigation.IncomingLinksViewModel
import com.solthariel.pawchan.navigation.LocalIncomingLinks
import com.solthariel.pawchan.navigation.PawchanApp
import com.solthariel.pawchan.thread.PostSelectionHost
import com.solthariel.pawchan.ui.InterfaceScalePreference
import com.solthariel.pawchan.ui.rememberInterfaceScale

class MainActivity : ComponentActivity() {
    private val incomingLinks: IncomingLinksViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingLinks.accept(intent.action, intent.dataString)
    }

    private val appLock: com.solthariel.pawchan.security.AppLockSession by viewModels {
        androidx.lifecycle.viewmodel.viewModelFactory {
            initializer {
                com.solthariel.pawchan.security
                    .AppLockSession(applicationContext)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.lifecycle.foreground()
    }

    override fun onStop() {
        if (!isChangingConfigurations) appLock.lifecycle.background()
        super.onStop()
    }

    private val screenOffReceiver =
        object : android.content.BroadcastReceiver() {
            override fun onReceive(
                context: android.content.Context,
                intent: Intent,
            ) {
                if (intent.action == Intent.ACTION_SCREEN_OFF) appLock.lifecycle.screenOff()
            }
        }

    override fun onPostResume() {
        super.onPostResume()
        appLock.lifecycle.finishForeground()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }

    private var attachedDensityDpi = 0

    override fun attachBaseContext(base: Context) {
        attachedDensityDpi = base.resources.configuration.densityDpi
        super.attachBaseContext(InterfaceScalePreference.attach(PawchanLocales.attach(base)))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (InterfaceScalePreference.staleAfterDensityChange(this, attachedDensityDpi, newConfig.densityDpi)) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            android.content.IntentFilter(Intent.ACTION_SCREEN_OFF),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (savedInstanceState == null) incomingLinks.accept(intent.action, intent.dataString)
        com.solthariel.pawchan.infrastructure
            .NotificationPermissionController(
                this,
                (application as PawchanApplication).preferences.notificationPrompt,
            ).requestOnce()
        enableEdgeToEdge()
        com.solthariel.pawchan.security
            .keepStartupWindowUntilLockChecked(this, appLock)
        setContent {
            com.solthariel.pawchan.security.AppLockHost(this, appLock) {
                com.solthariel.pawchan.backup.BackupRecoveryHost(
                    (application as PawchanApplication).backupRecovery,
                ) {
                    CompositionLocalProvider(
                        LocalIncomingLinks provides incomingLinks,
                        LocalInterfaceScale provides rememberInterfaceScale(),
                    ) {
                        PostSelectionHost { PawchanApp() }
                    }
                }
            }
        }
    }
}
