package sk.cvicko

import androidx.compose.ui.window.ComposeUIViewController
import androidx.room3.Room
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import sk.cvicko.data.AppDatabase
import sk.cvicko.data.DB_NAME
import sk.cvicko.data.Repository
import sk.cvicko.data.buildDatabase
import sk.cvicko.domain.ReportSchedule
import sk.cvicko.ui.App

private val repository: Repository by lazy {
    Repository(buildDatabase(Room.databaseBuilder<AppDatabase>(name = dbPath())))
}

@OptIn(ExperimentalForeignApi::class)
private fun dbPath(): String {
    val dir = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(dir?.path) + "/" + DB_NAME
}

/** Vstupný bod pre Xcode projekt (`iosApp`). */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    var controller: UIViewController? = null
    val platform = IosPlatform { controller }
    return ComposeUIViewController { App(repository, platform) }.also { controller = it }
}

class IosPlatform(private val controller: () -> UIViewController?) : Platform {
    override val appVersion: String
        get() = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

    @OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
    override fun shareMarkdown(fileName: String, markdown: String) {
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
        NSString.create(string = markdown).writeToURL(url, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        val vc = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        controller()?.presentViewController(vc, animated = true, completion = null)
    }

    override fun copyToClipboard(text: String) {
        UIPasteboard.generalPasteboard.string = text
    }

    /**
     * iOS nespúšťa kód appky v presný čas, preto sa naplánuje opakovaná lokálna notifikácia
     * a samotný report sa vytvorí pri najbližšom otvorení appky (App → runScheduledReport).
     */
    override fun scheduleWeeklyReport(schedule: ReportSchedule) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removePendingNotificationRequestsWithIdentifiers(listOf(NOTIFICATION_ID))
        if (!schedule.enabled) return
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            if (!granted) return@requestAuthorizationWithOptions
            val content = UNMutableNotificationContent().apply {
                setTitle("Cvičko")
                setBody("Report je pripravený")
                setSound(UNNotificationSound.defaultSound)
            }
            // NSDateComponents.weekday: 1 = nedeľa, 2 = pondelok … 7 = sobota
            val components = NSDateComponents().apply {
                setWeekday(((schedule.weekday + 1) % 7 + 1).toLong())
                setHour(schedule.hour.toLong())
                setMinute(0)
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = true)
            center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(NOTIFICATION_ID, content, trigger), null)
        }
    }

    private companion object {
        const val NOTIFICATION_ID = "weekly-report"
    }
}
