package sk.cvicko.data

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlin.time.Clock
import kotlin.uuid.Uuid

/*
 * Dátový model pripravený na sync so serverom:
 * každá tabuľka má UUID `id`, `updatedAt` (epoch ms) a `deleted` (tombstone).
 * Časy (začiatok tréningu, zápis) sú epoch ms, dátumy (meranie, týždeň reportu) ISO `RRRR-MM-DD`.
 */

fun newId(): String = Uuid.random().toString()
fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

/** Druh aktivity; `key` je hodnota v databáze a pri sync so serverom. */
enum class Kind(val key: String) {
    STRENGTH("strength"), CARDIO("cardio"), FUN("fun");

    companion object {
        fun of(key: String): Kind = entries.firstOrNull { it.key == key } ?: STRENGTH
    }
}

/** Jednotka silovej série: opakovania alebo sekundy. */
enum class RepUnit(val key: String) {
    REPS("reps"), SECONDS("s");

    companion object {
        fun of(key: String): RepUnit = entries.firstOrNull { it.key == key } ?: REPS
    }
}

/**
 * Partia svalov, ktorú aktivita precvičuje. Aktivita môže mať viac partií; v DB sa ukladajú
 * `key` hodnoty oddelené čiarkou (stĺpec `muscles`).
 */
enum class Muscle(val key: String, val label: String) {
    CHEST("chest", "Hrudník"),
    /** Celý chrbát: na postave a v pokrytí vyplní všetky časti chrbta ([BACK_PARTS]). */
    BACK("back", "Celý chrbát"),
    TRAPS("traps", "Horný chrbát (trapézy)"),
    LATS("lats", "Široký chrbtový"),
    LOWER_BACK("lower_back", "Spodný chrbát"),
    REAR_DELTS("rear_delts", "Zadné ramená"),
    SHOULDERS("shoulders", "Ramená"),
    BICEPS("biceps", "Biceps"),
    TRICEPS("triceps", "Triceps"),
    FOREARMS("forearms", "Predlaktia"),
    CORE("core", "Core a brucho"),
    GLUTES("glutes", "Zadok"),
    QUADS("quads", "Predné stehná"),
    HAMSTRINGS("hamstrings", "Zadné stehná"),
    CALVES("calves", "Lýtka"),
    FULL_BODY("full_body", "Celé telo");

    companion object {
        fun of(key: String): Muscle? = entries.firstOrNull { it.key == key }

        /** "chest,triceps" → {CHEST, TRICEPS}; neznáme kľúče sa ignorujú. */
        fun parse(keys: String): Set<Muscle> = keys.split(',').mapNotNull { of(it.trim()) }.toSet()

        /** Kľúče v poradí enumu, aby bol zápis stabilný. */
        fun format(muscles: Set<Muscle>): String = entries.filter { it in muscles }.joinToString(",") { it.key }

        /** Časti chrbta, ktoré pokrýva [BACK]. */
        val BACK_PARTS: Set<Muscle> = setOf(TRAPS, LATS, LOWER_BACK, REAR_DELTS)

        /** Partie, ktoré aktivita naozaj pokrýva: [BACK] sa rozpadne na všetky časti chrbta. */
        fun expand(muscles: Set<Muscle>): Set<Muscle> =
            if (BACK in muscles) muscles - BACK + BACK_PARTS else muscles
    }
}

@Entity(tableName = "activity")
data class Activity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val icon: String = "",
    val kind: Kind = Kind.STRENGTH,
    val repUnit: RepUnit = RepUnit.REPS,
    val increment: Double = 2.5,
    val defaultTarget: String = "",
    val description: String = "",
    val archived: Boolean = false,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
    /** Precvičované partie svalov (DB verzia 2, migrácia [sk.cvicko.data.MIGRATION_1_2]). */
    val muscles: Set<Muscle> = emptySet(),
)

@Entity(tableName = "training")
data class Training(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val icon: String = "",
    val venue: String = "",
    val description: String = "",
    val archived: Boolean = false,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Entity(tableName = "training_item", indices = [Index("trainingId"), Index("activityId")])
data class TrainingItem(
    @PrimaryKey val id: String = newId(),
    val trainingId: String,
    val activityId: String,
    val position: Int,
    val target: String = "",
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/** Deň plánu: 0 = pondelok … 6 = nedeľa. */
@Entity(tableName = "plan_day", indices = [Index("day", unique = true)])
data class PlanDay(
    @PrimaryKey val id: String = newId(),
    val day: Int,
    val trainingId: String? = null,
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/**
 * Tréning na konkrétny deň kalendára (DB verzia 3, migrácia [sk.cvicko.data.MIGRATION_2_3]).
 * Prebíja týždenný plán; `trainingId = null` znamená voľno. Tombstone = deň sa riadi týždenným plánom.
 * Pri zmene týždenného plánu sa minulé dni bez záznamu zafixujú, aby sa história kalendára nezmenila.
 */
@Entity(tableName = "day_plan", indices = [Index("date", unique = true)])
data class DayPlan(
    @PrimaryKey val id: String = newId(),
    /** ISO dátum RRRR-MM-DD. */
    val date: String,
    val trainingId: String? = null,
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/** Odcvičený (alebo prebiehajúci) tréning. */
@Entity(tableName = "session", indices = [Index("startedAt")])
data class Session(
    @PrimaryKey val id: String = newId(),
    val trainingId: String? = null,
    val trainingName: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Entity(tableName = "entry", indices = [Index("sessionId"), Index("activityId")])
data class Entry(
    @PrimaryKey val id: String = newId(),
    val sessionId: String,
    val activityId: String,
    val createdAt: Long = nowMs(),
    val weight: Double? = null,
    /** Opakovania, pri jednotke `s` sekundy. */
    val reps: Double? = null,
    val durationMin: Double? = null,
    val distanceKm: Double? = null,
    /** Náročnosť 1–10. */
    val rpe: Double? = null,
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Entity(tableName = "body_measurement", indices = [Index("date")])
data class BodyMeasurement(
    @PrimaryKey val id: String = newId(),
    /** ISO dátum RRRR-MM-DD. */
    val date: String,
    val weight: Double? = null,
    val waist: Double? = null,
    val note: String = "",
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Entity(tableName = "report", indices = [Index("weekStart", unique = true)])
data class Report(
    @PrimaryKey val id: String = newId(),
    /** Pondelok týždňa, ISO RRRR-MM-DD. */
    val weekStart: String,
    val createdAt: Long = nowMs(),
    val markdown: String,
    val auto: Boolean = false,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Entity(tableName = "setting")
data class Setting(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

object SettingKeys {
    const val PRINCIPLES = "principles"
    /** ISO dátum prvého spustenia – od neho sa počítajú vynechané dni. */
    const val START_DATE = "start_date"
    /** Pondelok týždňa posledného automatického reportu. */
    const val LAST_AUTO_REPORT = "last_auto_report"
    const val REPORT_AUTO = "report_auto"
    /** 0 = pondelok … 6 = nedeľa. */
    const val REPORT_WEEKDAY = "report_weekday"
    const val REPORT_HOUR = "report_hour"
    /** Verzia knižnice bežných cvikov, ktorá už bola do databázy doplnená ([Seed.LIBRARY_VERSION]). */
    const val LIBRARY_VERSION = "library_version"
    /** "1" = pri silových tréningoch ukazovať postavu s precvičenými partiami svalov. */
    const val SHOW_MUSCLES = "show_muscles"
    /** Posledná final verzia appky, ktorej „Čo je nové“ už používateľ videl (domain/WhatsNew.kt). */
    const val WHATS_NEW_SEEN = "whats_new_seen"
}
