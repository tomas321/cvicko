package sk.cvicko

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.room3.Room
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.workDataOf
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import sk.cvicko.data.AppDatabase
import sk.cvicko.data.DB_NAME
import sk.cvicko.data.Repository
import sk.cvicko.data.buildDatabase
import sk.cvicko.domain.REMINDER_HOURS
import sk.cvicko.domain.REMINDER_LATEST_HOUR
import sk.cvicko.domain.ReportSchedule
import sk.cvicko.domain.nextReminderAt
import sk.cvicko.domain.trainingReminder
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import java.io.File
import java.util.concurrent.TimeUnit

/** Jedna databáza pre celú appku (aktivita aj WorkManager). */
object AndroidDb {
    @Volatile private var db: AppDatabase? = null

    fun get(context: Context): AppDatabase = db ?: synchronized(this) {
        db ?: buildDatabase(
            Room.databaseBuilder<AppDatabase>(
                context = context.applicationContext,
                name = context.applicationContext.getDatabasePath(DB_NAME).absolutePath,
            ),
        ).also { db = it }
    }

    fun repository(context: Context) = Repository(get(context))
}

class AndroidPlatform(private val context: Context) : Platform {
    override val appVersion: String by lazy {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    override fun shareMarkdown(fileName: String, markdown: String) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, fileName).apply { writeText(markdown) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, markdown)
            putExtra(Intent.EXTRA_SUBJECT, fileName.removeSuffix(".md"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Zdieľať report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun copyToClipboard(text: String) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("Cvičko report", text))
    }

    override fun scheduleWeeklyReport(schedule: ReportSchedule) = ReportWorker.schedule(context, schedule)

    override fun scheduleTrainingReminders() = ReminderWorker.scheduleAll(context)
}

/**
 * Kontroluje raz za hodinu, či nenastal čas automatického reportu (rozhoduje [Repository.runScheduledReport],
 * ktorý je idempotentný). Ak sa report vytvorí, pošle notifikáciu „Report je pripravený“.
 */
class ReportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = AndroidDb.repository(applicationContext)
        repo.ensureSeeded()
        val report = repo.runScheduledReport(repo.journal.first())
        if (report != null) notifyReportReady(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK = "weekly-report"
        const val CHANNEL = "reports"

        fun schedule(context: Context, cfg: ReportSchedule) {
            val wm = WorkManager.getInstance(context)
            if (!cfg.enabled) {
                wm.cancelUniqueWork(WORK)
                return
            }
            val req = PeriodicWorkRequestBuilder<ReportWorker>(1, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun notifyReportReady(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Týždenné reporty", NotificationManager.IMPORTANCE_DEFAULT))
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pi = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle("Cvičko")
                .setContentText("Report je pripravený")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(1, n)
        }
    }
}

/**
 * Pripomienka dnešného tréningu o 15:00 a 18:00 (text a podmienky: [trainingReminder]).
 * Každý čas je samostatná jednorazová úloha WorkManagera; úloha jedného času po dobehnutí
 * naplánuje druhý čas, takže sa nikdy nenahrádza sama (spustenie appky ich len doplní).
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val hour = inputData.getInt(KEY_HOUR, REMINDER_HOURS.first())
        val repo = AndroidDb.repository(applicationContext)
        repo.ensureSeeded()
        val now = repo.now()
        if (now.hour < REMINDER_LATEST_HOUR) {
            repo.journal.first().trainingReminder(now.date, hour)?.let { notify(applicationContext, it) }
        }
        REMINDER_HOURS.filter { it != hour }.forEach { schedule(applicationContext, it, ExistingWorkPolicy.REPLACE) }
        return Result.success()
    }

    companion object {
        private const val KEY_HOUR = "hour"
        const val CHANNEL = "training-reminders"

        fun scheduleAll(context: Context) = REMINDER_HOURS.forEach { schedule(context, it, ExistingWorkPolicy.KEEP) }

        private fun schedule(context: Context, hour: Int, policy: ExistingWorkPolicy) {
            val tz = TimeZone.currentSystemDefault()
            val now = Clock.System.now()
            val next = nextReminderAt(now.toLocalDateTime(tz), hour).toInstant(tz)
            val req = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay((next - now).inWholeMilliseconds, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_HOUR to hour))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("training-reminder-$hour", policy, req)
        }

        private fun notify(context: Context, text: String) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pripomienky tréningu", NotificationManager.IMPORTANCE_DEFAULT))
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pi = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Cvičko")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(2, n)
        }
    }
}
