import androidx.compose.ui.window.ComposeUIViewController
import di.initKoin
import feature.redeem.notification.PushTopicClient
import feature.redeem.notification.RedeemNotificationUseCase
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Called once from the AppDelegate at launch, before any Firebase callback can arrive, so Koin is
 * up by the time [onPushTokenRefreshed] needs it. [pushTopicClient] comes from Swift (Firebase
 * Messaging lives in the iOS app, not in this framework), so the topic subscription can be driven
 * from shared code.
 */
fun setUpApp(pushTopicClient: PushTopicClient) {
    initKoin {
        modules(module { single<PushTopicClient> { pushTopicClient } })
    }
}

fun mainViewController() = ComposeUIViewController { ZzzArchiveApp() }

/** Firebase hands out a token at every launch and whenever it changes; topics belong to the token. */
fun onPushTokenRefreshed() {
    val useCase = KoinPlatform.getKoinOrNull()?.get<RedeemNotificationUseCase>() ?: return
    MainScope().launch { useCase.resubscribe() }
}
