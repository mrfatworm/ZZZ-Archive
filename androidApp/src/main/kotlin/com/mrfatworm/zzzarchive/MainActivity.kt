package com.mrfatworm.zzzarchive

import ZzzArchiveApp
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import feature.setting.data.PreferencesRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import ui.navigation.PendingNavigation
import utils.changePlatformLanguage

class MainActivity : ComponentActivity() {

    private val preferencesRepository: PreferencesRepository by inject()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        lifecycleScope.launch {
            val langCode = preferencesRepository.getLanguageCode().firstOrNull()
            if (langCode != null) {
                changePlatformLanguage(langCode)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationTap(intent)
    }

    /**
     * A push the system showed puts its data fields in the launch intent's extras; one shown by
     * [com.mrfatworm.zzzarchive.push.showRedeemCodesNotification] carries the same key.
     */
    private fun handleNotificationTap(intent: Intent?) {
        PendingNavigation.openScreen(intent?.getStringExtra(PendingNavigation.SCREEN_KEY))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen()
        enableEdgeToEdge()
        // On a restore the activity gets its original launch intent back; acting on it again would
        // pull the user to the redeem tab from wherever they had gone since.
        if (savedInstanceState == null) handleNotificationTap(intent)
        setContent {
            ZzzArchiveApp()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    ZzzArchiveApp()
}
