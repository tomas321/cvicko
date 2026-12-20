package sk.cvicko.domain

/**
 * „Čo je nové“: po aktualizácii na novú minor/major verziu sa pri prvom otvorení appky ukážu
 * sekcie CHANGELOG.md od naposledy videnej verzie po aktuálnu. Release candidate buildy (-rcN)
 * a zvýšenie len patch verzie popup neukazujú.
 */
data class AppVersion(val major: Int, val minor: Int, val patch: Int, val rc: Int? = null) : Comparable<AppVersion> {
    val isRc: Boolean get() = rc != null

    /** Final verzia je novšia než všetky svoje rc (1.2.0-rc2 < 1.2.0). */
    override fun compareTo(other: AppVersion): Int = compareValuesBy(
        this, other, { it.major }, { it.minor }, { it.patch }, { it.rc ?: Int.MAX_VALUE },
    )

    fun sameMinor(other: AppVersion) = major == other.major && minor == other.minor

    override fun toString() = "$major.$minor.$patch" + (rc?.let { "-rc$it" } ?: "")

    companion object {
        private val RE = Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:-rc(\d+))?$""")

        fun parse(s: String?): AppVersion? {
            val m = RE.find(s?.trim() ?: return null) ?: return null
            val (a, b, c, rc) = m.destructured
            return AppVersion(a.toInt(), b.toInt(), c.toInt(), rc.takeIf { it.isNotEmpty() }?.toInt())
        }
    }
}

/** Jedna vydaná verzia z CHANGELOG.md (bez [Unreleased]). [body] je Markdown s jednoriadkovými odrážkami. */
data class ChangelogRelease(val version: AppVersion, val date: String?, val body: String)

private val SECTION_RE = Regex("""^## \[([^\]]+)\](?:\s*-\s*(\S+))?""")
private val SUBSECTION_RE = Regex("""^###\s+(.+)$""")
private val LINK_REF_RE = Regex("""^\[[^\]]+\]:\s""")

/** Podsekcie, ktoré sa ukazujú používateľovi; „Internal“ (build, CI, release) a iné sa vynechávajú. */
val USER_FACING_SECTIONS = listOf("Added", "Changed", "Fixed", "Removed", "Security")

private class RawSection(val version: AppVersion, val date: String?, val lines: List<String>)

/**
 * Rozparsuje CHANGELOG.md (Keep a Changelog) na vydané verzie, najnovšia prvá. [Unreleased] sa vynecháva.
 * Body obsahuje len podsekcie [USER_FACING_SECTIONS] bez úvodného textu; verzia bez nich sa vynechá.
 * Staršie sekcie release candidatov (napr. 1.2.0-rc1) sa pripoja k svojej final verzii (podsekcie
 * Added/Changed/… sa zlúčia, úvodný text rc sa vynechá); rc bez final sekcie sa neukazuje.
 */
fun parseChangelog(md: String): List<ChangelogRelease> {
    val sections = mutableListOf<RawSection>()
    var current: Pair<AppVersion?, String?>? = null
    val lines = mutableListOf<String>()

    fun flush() {
        current?.first?.let { sections += RawSection(it, current?.second, joinWrapped(lines)) }
        lines.clear()
    }

    for (line in md.lines()) {
        val m = SECTION_RE.find(line)
        if (m != null) {
            flush()
            // [Unreleased] → verzia null, sekcia sa preskočí
            current = AppVersion.parse(m.groupValues[1]) to m.groupValues[2].takeIf { it.isNotEmpty() }
        } else if (current != null && !LINK_REF_RE.containsMatchIn(line)) {
            lines += line
        }
    }
    flush()

    val finals = sections.filter { !it.version.isRc }
    return finals.map { f ->
        val rcs = sections.filter { it.version.isRc && it.version.copy(rc = null) == f.version }
            .sortedByDescending { it.version }
        ChangelogRelease(f.version, f.date, mergeSections(f, rcs))
    }.filter { it.body.isNotBlank() }.sortedByDescending { it.version }
}

/** Spojí zalomené pokračovania odrážok a odstavcov do jedného riadku, odstráni `code` značky a prázdne riadky. */
private fun joinWrapped(lines: List<String>): List<String> {
    val out = mutableListOf<String>()
    var paragraphOpen = false
    for (raw in lines) {
        val line = raw.replace("`", "").trimEnd()
        when {
            line.isBlank() -> paragraphOpen = false
            paragraphOpen && !line.trimStart().startsWith("- ") && !line.startsWith("#") ->
                out[out.lastIndex] = out.last() + " " + line.trim()
            else -> {
                out += line.trimStart()
                paragraphOpen = !line.startsWith("#")
            }
        }
    }
    return out
}

/** Používateľské podsekcie v poradí [USER_FACING_SECTIONS] s položkami final verzie a potom jej rc. */
private fun mergeSections(final: RawSection, rcs: List<RawSection>): String {
    val groups = linkedMapOf<String, MutableList<String>>()
    for (sec in listOf(final) + rcs) {
        var heading: String? = null
        for (line in sec.lines) {
            val h = SUBSECTION_RE.find(line)
            if (h != null) heading = h.groupValues[1].trim()
            else if (heading != null) groups.getOrPut(heading) { mutableListOf() } += line
        }
    }
    return USER_FACING_SECTIONS.mapNotNull { h ->
        groups[h]?.takeIf { it.isNotEmpty() }?.let { "### $h\n\n" + it.joinToString("\n") }
    }.joinToString("\n\n")
}

/**
 * Rozhodnutie pri štarte appky.
 * @property releases sekcie na zobrazenie (prázdne = žiadny popup)
 * @property remember verzia, ktorá sa má uložiť ako videná (null = nič neukladať); pri popupe sa
 *   ukladá až po jeho zavretí
 */
data class WhatsNewDecision(val releases: List<ChangelogRelease>, val remember: String?)

/**
 * @param current verzia nainštalovanej appky (versionName)
 * @param lastSeen naposledy uložená videná verzia, null ak ešte nebola
 * @param existingInstall appka už mala dáta pred týmto spustením (aktualizácia, nie čerstvá inštalácia)
 */
fun decideWhatsNew(changelog: List<ChangelogRelease>, current: String, lastSeen: String?, existingInstall: Boolean): WhatsNewDecision {
    val cur = AppVersion.parse(current) ?: return WhatsNewDecision(emptyList(), null)
    // rc buildy nič neukazujú ani neukladajú – popup príde až s final verziou
    if (cur.isRc) return WhatsNewDecision(emptyList(), null)
    // ukladajú sa len final verzie; keby tam predsa bolo rc, berie sa ako „tesne pred“ svojou final verziou
    val seen = AppVersion.parse(lastSeen)?.let { if (it.isRc) it.copy(rc = 0) else it }

    val from: AppVersion = when {
        seen != null -> seen
        // čerstvá inštalácia: nič neukazovať, len si zapamätať verziu
        !existingInstall -> return WhatsNewDecision(emptyList(), cur.toString())
        // prvá verzia s touto funkciou na existujúcej inštalácii: ukáž aktuálnu minor verziu
        else -> AppVersion(cur.major, cur.minor, 0, rc = 0)
    }
    if (cur <= from) return WhatsNewDecision(emptyList(), null)
    // len patch: bez popupu, verzia sa ticho uloží
    if (seen != null && cur.sameMinor(seen)) return WhatsNewDecision(emptyList(), cur.toString())
    val releases = changelog.filter { it.version > from && it.version <= cur }
    return WhatsNewDecision(releases, cur.toString())
}
