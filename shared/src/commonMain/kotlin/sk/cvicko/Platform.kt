package sk.cvicko

import sk.cvicko.domain.ReportSchedule

/** Služby, ktoré sa líšia medzi Androidom a iOS. */
interface Platform {
    /** Zdieľanie / export Markdownu ako súboru `.md`. */
    fun shareMarkdown(fileName: String, markdown: String)
    fun copyToClipboard(text: String)
    /** Naplánuje (alebo zruší) automatický týždenný report podľa nastavenia. */
    fun scheduleWeeklyReport(schedule: ReportSchedule)
}
