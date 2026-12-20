package sk.cvicko

import sk.cvicko.domain.ReportSchedule

/** Služby, ktoré sa líšia medzi Androidom a iOS. */
interface Platform {
    /** Verzia nainštalovanej appky (versionName, napr. „1.2.0“ alebo „1.2.0-rc2“); prázdna, ak sa nedá zistiť. */
    val appVersion: String get() = ""
    /** Zdieľanie / export Markdownu ako súboru `.md`. */
    fun shareMarkdown(fileName: String, markdown: String)
    fun copyToClipboard(text: String)
    /** Naplánuje (alebo zruší) automatický týždenný report podľa nastavenia. */
    fun scheduleWeeklyReport(schedule: ReportSchedule)
    /** Naplánuje pripomienky o 15:00 a 18:00, ak dnešný plánovaný tréning ešte nie je odcvičený. */
    fun scheduleTrainingReminders() {}
}
