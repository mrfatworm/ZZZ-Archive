import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import di.initKoin
import feature.redeem.domain.RedeemCodeWatcher
import feature.redeem.domain.RedeemNotificationUseCase
import java.awt.Dimension
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.app_name
import zzzarchive.composeapp.generated.resources.img_logo
import zzzarchive.composeapp.generated.resources.redeem_notification_title

fun main() {
    configureSQLiteDriver()
    setupWindowDecorations()
    initKoin()
    application {
        RedeemCodeNotifications()
        Window(
            onCloseRequest = ::exitApplication,
            state = rememberWindowState(width = 1280.dp, height = 900.dp),
            title = stringResource(Res.string.app_name),
            icon = painterResource(Res.drawable.img_logo)
        ) {
            window.minimumSize = Dimension(400, 300)
            window.extendContentIntoTitleBar()
            ZzzArchiveApp(
                windowTopInset = windowTopInset,
                windowOverlay = { WindowTitleBar() }
            )
        }
    }
}

/**
 * Desktop has no push channel, so while the app runs it polls for new redeem codes and shows
 * them as OS notifications. AWT can only notify through a tray icon, so the icon is there only
 * while notifications are on.
 */
@Composable
private fun ApplicationScope.RedeemCodeNotifications() {
    val koin = remember { KoinPlatform.getKoin() }
    val watcher = remember { koin.get<RedeemCodeWatcher>() }
    val notificationUseCase = remember { koin.get<RedeemNotificationUseCase>() }
    val trayState = rememberTrayState()
    val enabled by notificationUseCase.isEnabled().collectAsState(initial = false)
    if (enabled) {
        Tray(
            icon = painterResource(Res.drawable.img_logo),
            state = trayState,
            tooltip = stringResource(Res.string.app_name)
        )
    }
    LaunchedEffect(watcher) {
        watcher.newCodes().collect { codes ->
            // Read per notification: this sits outside the app's UI tree, which is what gets rebuilt
            // when the user switches language.
            val title = getString(Res.string.redeem_notification_title)
            trayState.sendNotification(Notification(title, codes.joinToString(" · ") { it.code }))
        }
    }
}

fun configureSQLiteDriver() {
    val isSandboxed = System.getenv("APP_SANDBOX_CONTAINER_ID") != null
    if (isSandboxed) {
        val resourcesPath = System.getProperty("compose.application.resources.dir")
        System.setProperty("androidx.sqlite.driver.bundled.path", resourcesPath)
    }
}
