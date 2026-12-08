import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import di.initKoin
import feature.redeem.data.push.PushTopicClient
import feature.redeem.domain.RedeemNotificationUseCase
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import ui.theme.SystemVerticalBar
import ui.theme.systemVerticalBarState
import ui.utils.NavigationRailSide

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

/**
 * The system's vertical status bar as the iOS shell reads it; see [SystemVerticalBar]. It is read
 * in Swift because the UIKit that Kotlin binds predates `verticalBarEdge` and `reservedRegions`.
 * Lengths are in points.
 *
 * @param edge `"leading"` or `"trailing"`, or null where the system places no vertical bar.
 * @param width The safe area inset on that edge.
 * @param topClearance How far down the system's indicators reach, or null when it did not say.
 * @param columnOuterMargin What the system leaves between its indicators and the screen edge, or
 * null when it did not say (iOS 27.1).
 * @param columnInnerMargin The same towards the content; null when [columnOuterMargin] is.
 */
fun updateSystemVerticalBar(
    edge: String?,
    width: Double,
    topClearance: Double?,
    columnOuterMargin: Double?,
    columnInnerMargin: Double?
) {
    val side = when (edge) {
        "leading" -> NavigationRailSide.Start
        "trailing" -> NavigationRailSide.End
        else -> null
    }
    systemVerticalBarState.value = SystemVerticalBar.of(
        side = side,
        width = width.dp,
        topClearance = topClearance?.dp,
        columnOuterMargin = columnOuterMargin?.dp,
        columnInnerMargin = columnInnerMargin?.dp
    )
}
