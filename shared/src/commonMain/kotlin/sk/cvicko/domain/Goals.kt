package sk.cvicko.domain

/** Silový cieľ „S×A–B“: počet sérií a rozsah opakovaní. */
data class StrengthGoal(val sets: Int, val min: Int, val max: Int)

/** Kardio cieľ podľa spodnej hranice: buď minúty, alebo kilometre. */
sealed interface CardioGoal {
    data class Minutes(val minutes: Double) : CardioGoal
    data class Km(val km: Double) : CardioGoal
}

private val STRENGTH_RE = Regex("""(\d+)\s*[×x]\s*(\d+)(?:\s*[–-]\s*(\d+))?""")
private val CARDIO_METERS_RE = Regex("""(\d+)(?:\s*[–-]\s*\d+)?\s*[×x]\s*(\d+)\s*m\b""")
private val CARDIO_HOURS_RE = Regex("""(\d+(?:\.\d+)?)(?:\s*[–-]\s*\d+(?:\.\d+)?)?\s*h\b""")
private val CARDIO_MINUTES_RE = Regex("""(\d+(?:\.\d+)?)(?:\s*[–-]\s*\d+(?:\.\d+)?)?\s*min""")

fun parseStrengthGoal(target: String?): StrengthGoal? {
    val m = STRENGTH_RE.find(target ?: "") ?: return null
    val min = m.groupValues[2].toInt()
    val max = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt() ?: min
    return StrengthGoal(sets = m.groupValues[1].toInt(), min = min, max = max)
}

fun parseCardioGoal(target: String?): CardioGoal? {
    val t = (target ?: "").replace(',', '.')
    CARDIO_METERS_RE.find(t)?.let { m ->
        return CardioGoal.Km(m.groupValues[1].toInt() * m.groupValues[2].toInt() / 1000.0)
    }
    CARDIO_HOURS_RE.find(t)?.let { m -> return CardioGoal.Minutes(m.groupValues[1].toDouble() * 60) }
    CARDIO_MINUTES_RE.find(t)?.let { m -> return CardioGoal.Minutes(m.groupValues[1].toDouble()) }
    return null
}
