package sk.cvicko.data

import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.Transaction
import androidx.room3.Upsert
import androidx.room3.migration.Migration
import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow

class Converters {
    @ColumnTypeConverter fun kindToKey(k: Kind): String = k.key
    @ColumnTypeConverter fun keyToKind(s: String): Kind = Kind.of(s)
    @ColumnTypeConverter fun unitToKey(u: RepUnit): String = u.key
    @ColumnTypeConverter fun keyToUnit(s: String): RepUnit = RepUnit.of(s)
    @ColumnTypeConverter fun musclesToKeys(m: Set<Muscle>): String = Muscle.format(m)
    @ColumnTypeConverter fun keysToMuscles(s: String): Set<Muscle> = Muscle.parse(s)
}

/**
 * Všetky dotazy appky. Mazanie je mäkké (tombstone `deleted = 1`), aby sa dalo neskôr synchronizovať;
 * pozorovacie dotazy vracajú aj tombstones a filtruje ich až [sk.cvicko.domain.Journal].
 */
@Dao
interface CvickoDao {
    @Query("SELECT * FROM activity") fun activities(): Flow<List<Activity>>
    @Query("SELECT * FROM training") fun trainings(): Flow<List<Training>>
    @Query("SELECT * FROM training_item") fun trainingItems(): Flow<List<TrainingItem>>
    @Query("SELECT * FROM plan_day") fun planDays(): Flow<List<PlanDay>>
    @Query("SELECT * FROM day_plan") fun dayPlans(): Flow<List<DayPlan>>
    @Query("SELECT * FROM session") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM entry") fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM body_measurement") fun body(): Flow<List<BodyMeasurement>>
    @Query("SELECT * FROM report WHERE deleted = 0 ORDER BY weekStart DESC") fun reports(): Flow<List<Report>>
    @Query("SELECT * FROM setting WHERE deleted = 0") fun settings(): Flow<List<Setting>>

    @Query("SELECT COUNT(*) FROM activity") suspend fun activityCount(): Int
    @Query("SELECT * FROM activity") suspend fun allActivities(): List<Activity>
    @Query("SELECT * FROM session WHERE id = :id") suspend fun session(id: String): Session?
    @Query("SELECT * FROM plan_day WHERE deleted = 0") suspend fun allPlanDays(): List<PlanDay>
    @Query("SELECT * FROM day_plan") suspend fun allDayPlans(): List<DayPlan>
    @Query("SELECT * FROM day_plan WHERE date = :date") suspend fun dayPlanFor(date: String): DayPlan?
    @Query("SELECT * FROM training_item WHERE trainingId = :trainingId AND deleted = 0")
    suspend fun itemsOf(trainingId: String): List<TrainingItem>
    @Query("SELECT * FROM report WHERE weekStart = :weekStart") suspend fun reportFor(weekStart: String): Report?
    @Query("SELECT value FROM setting WHERE `key` = :key AND deleted = 0") suspend fun setting(key: String): String?
    @Query("SELECT COUNT(*) FROM entry WHERE activityId = :activityId AND deleted = 0") suspend fun entryCountForActivity(activityId: String): Int
    @Query("SELECT COUNT(*) FROM session WHERE trainingId = :trainingId AND deleted = 0") suspend fun sessionCountForTraining(trainingId: String): Int
    @Query("SELECT COUNT(*) FROM training_item WHERE activityId = :activityId AND deleted = 0") suspend fun itemCountForActivity(activityId: String): Int
    @Query("SELECT * FROM session WHERE finishedAt IS NULL AND deleted = 0 ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSession(): Session?

    @Upsert suspend fun upsertActivity(a: Activity)
    @Upsert suspend fun upsertActivities(a: List<Activity>)
    @Upsert suspend fun upsertTraining(t: Training)
    @Upsert suspend fun upsertTrainings(t: List<Training>)
    @Upsert suspend fun upsertItems(i: List<TrainingItem>)
    @Upsert suspend fun upsertPlanDay(p: PlanDay)
    @Upsert suspend fun upsertPlanDays(p: List<PlanDay>)
    @Upsert suspend fun upsertDayPlan(d: DayPlan)
    @Upsert suspend fun upsertDayPlans(d: List<DayPlan>)
    @Upsert suspend fun upsertSession(s: Session)
    @Upsert suspend fun upsertEntry(e: Entry)
    @Upsert suspend fun upsertBody(b: BodyMeasurement)
    @Upsert suspend fun upsertReport(r: Report)
    @Upsert suspend fun upsertSetting(s: Setting)

    @Query("UPDATE entry SET deleted = 1, updatedAt = :now WHERE id = :id") suspend fun deleteEntry(id: String, now: Long)
    @Query("UPDATE entry SET deleted = 1, updatedAt = :now WHERE sessionId = :sessionId") suspend fun deleteEntriesOf(sessionId: String, now: Long)
    @Query("UPDATE session SET deleted = 1, updatedAt = :now WHERE id = :id") suspend fun deleteSession(id: String, now: Long)
    @Query("UPDATE training_item SET deleted = 1, updatedAt = :now WHERE trainingId = :trainingId AND deleted = 0")
    suspend fun deleteItemsOf(trainingId: String, now: Long)
    @Query("UPDATE body_measurement SET deleted = 1, updatedAt = :now WHERE id = :id") suspend fun deleteBody(id: String, now: Long)
    @Query("UPDATE report SET deleted = 1, updatedAt = :now WHERE id = :id") suspend fun deleteReport(id: String, now: Long)
    @Query("UPDATE plan_day SET trainingId = NULL, updatedAt = :now WHERE trainingId = :trainingId") suspend fun clearPlanFor(trainingId: String, now: Long)

    /**
     * Prvé spustenie: vstavané aktivity, knižnica cvikov, zásady a dátum prvého spustenia.
     * Tréningy ani týždenný plán sa nevkladajú, používateľ si ich zostaví sám.
     */
    @Transaction
    suspend fun seed(activities: List<Activity>, principles: String, startDate: String) {
        upsertActivities(activities + Seed.libraryActivities(activities.map { it.name }))
        upsertSetting(Setting(SettingKeys.PRINCIPLES, principles))
        upsertSetting(Setting(SettingKeys.START_DATE, startDate))
        upsertSetting(Setting(SettingKeys.LIBRARY_VERSION, Seed.LIBRARY_VERSION.toString()))
    }

    /**
     * Existujúca inštalácia: doplní nové cviky z knižnice, ktoré tam ešte nie sú (ani zmazané či archivované),
     * a vstavaným aktivitám bez partií svalov doplní partie podľa seedu.
     */
    @Transaction
    suspend fun addLibrary() {
        val existing = allActivities()
        upsertActivities(Seed.musclesForExisting(existing, nowMs()))
        upsertActivities(Seed.libraryActivities(existing.map { it.name }))
        upsertSetting(Setting(SettingKeys.LIBRARY_VERSION, Seed.LIBRARY_VERSION.toString()))
    }

    /** Uloží tréning a nahradí jeho položky (staré dostanú tombstone). */
    @Transaction
    suspend fun saveTraining(training: Training, items: List<TrainingItem>, now: Long) {
        upsertTraining(training)
        deleteItemsOf(training.id, now)
        upsertItems(items)
    }

    /** Úprava odcvičeného tréningu: hlavička, nové/zmenené záznamy a zmazané záznamy naraz. */
    @Transaction
    suspend fun saveSessionEdit(session: Session, entries: List<Entry>, deletedIds: List<String>, now: Long) {
        upsertSession(session)
        entries.forEach { upsertEntry(it) }
        deletedIds.forEach { deleteEntry(it, now) }
    }

    /** Zmena týždenného plánu spolu so zafixovaním minulých dní, ktorých sa týka. */
    @Transaction
    suspend fun savePlanDays(days: List<PlanDay>, frozen: List<DayPlan>) {
        upsertDayPlans(frozen)
        upsertPlanDays(days)
    }

    @Transaction
    suspend fun cancelSession(id: String, now: Long) {
        deleteEntriesOf(id, now)
        deleteSession(id, now)
    }
}

@Database(
    entities = [
        Activity::class, Training::class, TrainingItem::class, PlanDay::class, Session::class,
        Entry::class, BodyMeasurement::class, Report::class, Setting::class, DayPlan::class,
    ],
    version = 3,
)
@ColumnTypeConverters(Converters::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CvickoDao
}

// Room vygeneruje `actual` implementácie pre každú platformu.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DB_NAME = "cvicko.db"

/** 1 → 2: partie svalov pri aktivite. */
val MIGRATION_1_2 = Migration(1, 2) { connection ->
    connection.execSQL("ALTER TABLE activity ADD COLUMN muscles TEXT NOT NULL DEFAULT ''")
}

/** 2 → 3: tréning na konkrétny deň kalendára ([DayPlan]). */
val MIGRATION_2_3 = Migration(2, 3) { connection ->
    connection.execSQL(
        "CREATE TABLE IF NOT EXISTS `day_plan` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `trainingId` TEXT, " +
            "`note` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    )
    connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_day_plan_date` ON `day_plan` (`date`)")
}

fun buildDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
