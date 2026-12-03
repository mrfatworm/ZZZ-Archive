import UIKit
import UserNotifications
import FirebaseCore
import FirebaseMessaging
import ComposeApp

/// Firebase and APNs setup, and where a tapped redeem-code notification is handed to the app.
class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // Koin first: Firebase may report a token as soon as it is configured.
        MainViewControllerKt.setUpApp(pushTopicClient: IosPushTopicClient())
        if let options = Self.firebaseOptions() {
            FirebaseApp.configure(options: options)
            Messaging.messaging().delegate = self
        }
        UNUserNotificationCenter.current().delegate = self
        // Registering needs no permission; it only fetches the APNs token. Whether anything is
        // shown is decided by the notification permission the app asks for in the redeem tab.
        application.registerForRemoteNotifications()
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        guard FirebaseApp.app() != nil else { return }
        Messaging.messaging().apnsToken = deviceToken
    }

    /// Called at every launch and whenever the token changes. A topic belongs to the token it was
    /// subscribed with, so subscribe again; Android does the same in `onNewToken`.
    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard fcmToken != nil else { return }
        MainViewControllerKt.onPushTokenRefreshed()
    }

    /// Show the banner even while the app is open.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let screen = response.notification.request.content.userInfo[PendingNavigation.shared.SCREEN_KEY] as? String
        PendingNavigation.shared.openScreen(screen: screen)
        completionHandler()
    }

    /// Dev and Live are separate Firebase apps, so each bundle id reads its own plist. Without
    /// one the app still runs, just without push: turning notifications on then reports failure.
    private static func firebaseOptions() -> FirebaseOptions? {
        let isDev = Bundle.main.bundleIdentifier?.hasSuffix(".dev") == true
        let name = isDev ? "GoogleService-Info-Dev" : "GoogleService-Info"
        guard let path = Bundle.main.path(forResource: name, ofType: "plist"),
              let options = FirebaseOptions(contentsOfFile: path) else {
            print("\(name).plist is missing from the app bundle; push notifications are off")
            return nil
        }
        return options
    }
}

/// Firebase topic calls for the shared code, which cannot link Firebase itself.
class IosPushTopicClient: NSObject, PushTopicClient {
    func subscribe(topic: String, onResult: @escaping (KotlinBoolean) -> Void) {
        guard FirebaseApp.app() != nil else { return onResult(KotlinBoolean(bool: false)) }
        Messaging.messaging().subscribe(toTopic: topic) { error in
            onResult(KotlinBoolean(bool: error == nil))
        }
    }

    func unsubscribe(topic: String, onResult: @escaping (KotlinBoolean) -> Void) {
        guard FirebaseApp.app() != nil else { return onResult(KotlinBoolean(bool: false)) }
        Messaging.messaging().unsubscribe(fromTopic: topic) { error in
            onResult(KotlinBoolean(bool: error == nil))
        }
    }
}
