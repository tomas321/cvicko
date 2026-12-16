package sk.cvicko.data

import sk.cvicko.data.Muscle.BACK
import sk.cvicko.data.Muscle.BICEPS
import sk.cvicko.data.Muscle.CALVES
import sk.cvicko.data.Muscle.CHEST
import sk.cvicko.data.Muscle.CORE
import sk.cvicko.data.Muscle.FOREARMS
import sk.cvicko.data.Muscle.FULL_BODY
import sk.cvicko.data.Muscle.GLUTES
import sk.cvicko.data.Muscle.HAMSTRINGS
import sk.cvicko.data.Muscle.LATS
import sk.cvicko.data.Muscle.LOWER_BACK
import sk.cvicko.data.Muscle.QUADS
import sk.cvicko.data.Muscle.REAR_DELTS
import sk.cvicko.data.Muscle.SHOULDERS
import sk.cvicko.data.Muscle.TRAPS
import sk.cvicko.data.Muscle.TRICEPS

/**
 * Prvotný obsah appky. Kardio, zábava a plán sú prevzaté zo `server/app/seed.py`,
 * silové tréningy A/B sú nové: len jednoručky, bez coru (ten rieši kruhový tréning) a bez mŕtveho ťahu.
 *
 * Nová inštalácia dostane len aktivity ([activities] a [library]). Tréningy, plán a zásady ([trainings],
 * [plan], [principles]) sú ukážkový program: do databázy sa nevkladajú, používateľ si tréningy zostaví sám.
 */
object Seed {
    data class A(val key: String, val icon: String, val name: String, val kind: Kind, val unit: RepUnit, val increment: Double, val target: String, val description: String)
    data class I(val activity: String, val target: String, val note: String)
    data class T(val key: String, val icon: String, val name: String, val venue: String, val description: String, val items: List<I>)

    private const val SETS = "3×8–12"

    val activities = listOf(
        // Sila A
        A("goblet", "🏋️", "Goblet drep", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Jednoručku drž zvislo pri hrudníku, lakte medzi kolenami. Stehná aspoň rovnobežne so zemou, chrbát rovný."),
        A("db_bench", "🏋️", "Tlak s jednoručkami na lavičke", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Lopatky stiahnuté k sebe, lakte asi 45° od tela, dole až k hrudníku. Zapisuj váhu jednej jednoručky."),
        A("hipthrust", "🍑", "Hip thrust s jednoručkou", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Lopatky o lavičku, jednoručka na bokoch. Hore na 1 s zatni zadok, rebrá dole, neprehýbaj sa v krížoch."),
        A("ohp", "🏋️", "Tlak jednoručiek nad hlavu v stoji", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Brucho a zadok spevnené, nepreháňaj sa v krížoch. Zapisuj váhu jednej jednoručky."),
        A("lunge", "🦵", "Výpady s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Dlhý krok, zadné koleno tesne nad zem, trup vzpriamený. Opakovania na každú nohu, váha jednej jednoručky."),
        A("french", "💪", "Francúzsky tlak s jednoručkou", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "V ľahu na lavičke alebo v sede, jednoručka oboma rukami. Lakte smerujú hore a nehýbu sa, pohyb len v lakťoch."),
        // Sila B
        A("stepup", "🪜", "Step-up na lavičku s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Celé chodidlo na lavičke, vytláčaj sa prednou nohou, nie odrazom zadnej. Opakovania na každú nohu."),
        A("row1", "🏋️", "Príťah jednoručky v predklone jednou rukou", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Koleno a ruka o lavičku, rovný chrbát. Ťahaj lakeť k boku, dole plne vystri. Opakovania na každú ruku."),
        A("bulgar", "🏋️", "Bulharský drep s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Zadná noha na lavičke, váha na prednej päte, trup mierne vpred. Opakovania na každú nohu, váha jednej jednoručky."),
        A("reardelt", "🦅", "Rozpažovanie v predklone s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "Predklon s rovným chrbtom, lakte mierne pokrčené. Upaž po výšku ramien, lopatky k sebe, pomaly dole."),
        A("calf", "🦶", "Výpony na lýtka s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Špičky na schodíku alebo kotúči, päty dole do strečingu, hore na 1 s zastav. Váha jednej jednoručky."),
        A("curl", "💪", "Bicepsový zdvih s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "Lakte pri tele, bez hojdania trupom, dole pomaly a do plného vystretia. Váha jednej jednoručky."),
        // kardio a zábava
        A("swim_int", "🏊", "Plávanie – intervaly", Kind.CARDIO, RepUnit.REPS, 0.0, "8–10× 100 m, pauza 30 s",
            "Rozplávanie 200 m, potom intervaly svižným tempom, na záver 100–200 m voľne."),
        A("swim_easy", "🏊", "Plávanie – pokojné", Kind.CARDIO, RepUnit.REPS, 0.0, "30–45 min",
            "Tempo, pri ktorom by si vedel hovoriť. Regenerácia a objem."),
        A("bike_long", "🚴", "Bicykel – dlhá jazda", Kind.CARDIO, RepUnit.REPS, 0.0, "1,5–3 h",
            "Pokojné tempo, dá sa rozprávať. V zime trenažér 60–90 min."),
        A("circuit", "🔁", "Kruhový tréning", Kind.CARDIO, RepUnit.REPS, 0.0, "podľa lekcie",
            "Lekcia kruhového tréningu. Zapíš čas a náročnosť."),
        A("climb", "🧗", "Lezenie", Kind.FUN, RepUnit.REPS, 0.0, "",
            "Pre radosť. Zapisuje sa len čas."),
        A("ski", "⛷️", "Lyžovanie / freestyle", Kind.FUN, RepUnit.REPS, 0.0, "",
            "Lyžiarsky deň nahrádza dlhú jazdu na bicykli."),
    )

    /**
     * Knižnica bežných cvikov: nie sú v žiadnom tréningu, dajú sa pridať do tréningu alebo mimo plánu.
     * Pri novej inštalácii sa vložia spolu so seedom, v existujúcej inštalácii ich doplní
     * [sk.cvicko.data.Repository.ensureSeeded] (len tie, ktorých názov ešte nie je v databáze).
     * Pri pridaní ďalších cvikov zvýš [LIBRARY_VERSION].
     */
    const val LIBRARY_VERSION = 2

    val library = listOf(
        // silové s jednoručkami
        A("db_squat", "🏋️", "Drep s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Jednoručky voľne pri bokoch, chodidlá na šírku ramien. Zadok dozadu, kolená smerom nad špičky, päty na zemi, chrbát rovný."),
        A("db_incline", "🏋️", "Tlak s jednoručkami na šikmej lavičke", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Lavička na 30–45°, lopatky stiahnuté. Jednoručky dole k hornej časti hrudníka, hore nad ramená. Váha jednej jednoručky."),
        A("bb_bench", "🏋️", "Tlak s olympijskou osou na lavičke", Kind.STRENGTH, RepUnit.REPS, 2.5, SETS,
            "Lopatky stiahnuté, chodidlá pevne na zemi. Os spúšťaj kontrolovane k spodku hrudníka, lakte asi 45° od tela. Zapisuj celkovú váhu vrátane osi (20 kg). Pri ťažkej váhe s dopomocou."),
        A("db_fly", "🦋", "Rozpažovanie s jednoručkami na lavičke", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "V ľahu, lakte mierne pokrčené a pevné. Rozpaž len po úroveň ramien, cíť pretiahnutie hrudníka, hore oblúkom."),
        A("lateral", "🦅", "Upažovanie s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "V stoji, lakte mierne pokrčené. Upaž do výšky ramien bez hojdania trupom, dole pomaly. Ľahká váha stačí."),
        A("shrug", "🤷", "Pokrčenie ramien s jednoručkami", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Jednoručky pri bokoch, ruky vystreté. Ramená ťahaj rovno hore k ušiam, hore 1 s podrž, bez krúženia."),
        // s vlastnou váhou
        A("pushup", "🙌", "Kľuky", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×10–20",
            "Dlane pod ramenami, telo v jednej línii od hlavy po päty. Hrudník takmer k zemi, lakte asi 45° od tela. Ľahšie z kolien."),
        A("pullup", "🤸", "Zhyby na hrazde", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×5–10",
            "Nadhmat o niečo širšie ako ramená. Z plného visu ťahaj bradu nad hrazdu, lopatky dole a k sebe, bez švihu."),
        A("dips", "💪", "Kliky na bradlách", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×6–12",
            "Ramená dole od uší, mierny predklon. Klesaj, kým lakte nie sú v 90°, a vytlač sa hore. Ľahšie na lavičke za chrbtom."),
        // chrbát, zadné ramená, zadné stehná a lýtka (knižnica verzie 2: aspoň 3 cviky na každú partiu)
        A("chest_row", "🏋️", "Príťah jednoručiek v ľahu na šikmej lavičke", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "Lavička na 30–45°, ľahni si na ňu bruchom. Ťahaj jednoručky k bokom, lopatky k sebe, dole plne vystri. Chrbát nič nedrží. Váha jednej jednoručky."),
        A("pullover", "🏋️", "Pullover s jednoručkou", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "V ľahu na lavičke drž jednoručku oboma rukami nad hrudníkom. S mierne pokrčenými lakťami ju veď oblúkom za hlavu, kým cítiš pretiahnutie, a späť nad hrudník."),
        A("face_pull", "🎯", "Face pull s odporovou gumou", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×12–15",
            "Gumu uchyť vo výške tváre. Ťahaj konce k očiam, lakte vysoko a od seba, na konci stiahni lopatky. Pomaly späť."),
        A("hyperext", "🔙", "Hyperextenzie (spätné zdvihy trupu)", Kind.STRENGTH, RepUnit.REPS, 2.0, "3×10–15",
            "Na lavici na hyperextenzie alebo v ľahu na bruchu cez fitloptu. Trup spúšťaj s rovným chrbtom a dvíhaj len po líniu s nohami, neprehýbaj sa. Záťaž je jednoručka pri hrudníku, začni bez nej."),
        A("superman", "🦸", "Superman", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×10–12",
            "V ľahu na bruchu, ruky vpred. Naraz zdvihni ruky, hrudník a nohy pár centimetrov od zeme, 2 s podrž a pomaly dole. Krk drž v predĺžení chrbta."),
        A("leg_curl", "🦵", "Zakopávanie s jednoručkou v ľahu", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "V ľahu na bruchu na lavičke, jednoručku pevne drž medzi chodidlami. Pritiahni päty k zadku a pomaly späť, boky ostávajú na lavičke. Stačí ľahká váha."),
        A("bridge_1leg", "🌉", "Mostík jednonož s pätou na lavičke", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×8–12",
            "V ľahu na chrbte, päta jednej nohy na lavičke, druhá noha hore. Vytlač boky hore cez pätu, hore 1 s podrž. Opakovania na každú nohu."),
        A("calf_1leg", "🦶", "Výpony jednonož na schodíku", Kind.STRENGTH, RepUnit.REPS, 1.0, SETS,
            "Špička jednej nohy na hrane schodíka, rukou sa pridrž. Plný rozsah, hore 1 s podrž. Jednoručka v ruke na strane nohy. Opakovania na každú nohu."),
        A("calf_seated", "🦶", "Výpony v sede s jednoručkou", Kind.STRENGTH, RepUnit.REPS, 2.0, SETS,
            "V sede na lavičke, špičky na kotúči, jednoručka položená na kolenách. Päty dole do strečingu a hore na 1 s. Precvičí hlavne spodný lýtkový sval."),
        // core a kondícia (na kruhový tréning, nie na silový)
        A("plank", "🧱", "Plank (doska)", Kind.STRENGTH, RepUnit.SECONDS, 0.0, "3×30–60 s",
            "Opora o predlaktia, lakte pod ramenami. Telo rovné, zadok a brucho zatnuté, neprehýbaj sa v krížoch. Patrí do kruhového tréningu."),
        A("burpee", "🔥", "Angličáky (burpees)", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×10",
            "Drep, dlane na zem, vyskoč nohami do kľuku, vráť nohy späť a vyskoč hore s rukami nad hlavou. Plynulo, ale technicky."),
        A("side_plank", "📐", "Bočný plank", Kind.STRENGTH, RepUnit.SECONDS, 0.0, "3×20–40 s",
            "Opora o predlaktie, lakeť pod ramenom, telo v jednej línii a boky hore. Zapisuj čas na jednu stranu. Patrí do kruhového tréningu."),
        A("dead_bug", "🐞", "Dead bug", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×8–10",
            "V ľahu na chrbte, ruky hore, kolená v 90°. Spodný chrbát pritlačený k zemi, pomaly vystri opačnú ruku a nohu a vráť sa. Opakovania na každú stranu."),
        A("bird_dog", "🐕", "Bird dog", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×8–10",
            "Na štyroch, chrbát rovný. Vystri opačnú ruku a nohu do línie s trupom, 2 s podrž, panva sa nehýbe. Opakovania na každú stranu."),
        // kardio
        A("run", "🏃", "Beh", Kind.CARDIO, RepUnit.REPS, 0.0, "30–45 min",
            "Väčšinou pokojným tempom, pri ktorom sa dá rozprávať. Krátky krok, dopad pod telo. Zapisuj čas a vzdialenosť."),
        A("hike", "🥾", "Turistika / rýchla chôdza", Kind.CARDIO, RepUnit.REPS, 0.0, "1–3 h",
            "Svižná chôdza alebo turistika do kopca. Nenáročné na kĺby, dobré na voľnejšie dni. Zapisuj čas a vzdialenosť."),
        A("rower", "🚣", "Veslovací trenažér", Kind.CARDIO, RepUnit.REPS, 0.0, "20–30 min",
            "Poradie: nohy, trup, ruky; späť naopak. Väčšinu sily daj z nôh, chrbát rovný. Zapisuj čas a vzdialenosť."),
        A("rope", "🪢", "Švihadlo", Kind.CARDIO, RepUnit.REPS, 0.0, "10× 1 min, pauza 30 s",
            "Skáč nízko na špičkách, švihaj zápästiami, nie celými rukami. Dobré na rozcvičku alebo krátke intervaly."),
        // ostatné
        A("stretch", "🧘", "Strečing a mobilita", Kind.FUN, RepUnit.REPS, 0.0, "10–20 min",
            "Pomalé naťahovanie bez hmitania, každú polohu 30–60 s. Bedrá, hrudník, ramená a lýtka. Hodí sa po tréningu alebo vo voľný deň."),
    )

    /** Partie svalov pre vstavané aktivity a knižnicu (podľa kľúča). */
    val muscles: Map<String, Set<Muscle>> = mapOf(
        "goblet" to setOf(QUADS, GLUTES),
        "db_bench" to setOf(CHEST, TRICEPS, SHOULDERS),
        "hipthrust" to setOf(GLUTES, HAMSTRINGS),
        "ohp" to setOf(SHOULDERS, TRICEPS),
        "lunge" to setOf(QUADS, GLUTES),
        "french" to setOf(TRICEPS),
        "stepup" to setOf(QUADS, GLUTES),
        "row1" to setOf(LATS, TRAPS, BICEPS),
        "bulgar" to setOf(QUADS, GLUTES),
        "reardelt" to setOf(REAR_DELTS, TRAPS),
        "calf" to setOf(CALVES),
        "curl" to setOf(BICEPS, FOREARMS),
        "swim_int" to setOf(FULL_BODY),
        "swim_easy" to setOf(FULL_BODY),
        "bike_long" to setOf(QUADS, GLUTES, CALVES),
        "circuit" to setOf(FULL_BODY, CORE),
        "climb" to setOf(LATS, FOREARMS, BICEPS),
        "ski" to setOf(QUADS, GLUTES),
        "db_squat" to setOf(QUADS, GLUTES),
        "db_incline" to setOf(CHEST, SHOULDERS, TRICEPS),
        "bb_bench" to setOf(CHEST, TRICEPS, SHOULDERS),
        "db_fly" to setOf(CHEST),
        "lateral" to setOf(SHOULDERS),
        "shrug" to setOf(TRAPS, FOREARMS),
        "pushup" to setOf(CHEST, TRICEPS, SHOULDERS),
        "pullup" to setOf(LATS, BICEPS, FOREARMS),
        "dips" to setOf(TRICEPS, CHEST),
        "plank" to setOf(CORE),
        "chest_row" to setOf(LATS, TRAPS, REAR_DELTS),
        "pullover" to setOf(LATS, CHEST),
        "face_pull" to setOf(REAR_DELTS, TRAPS),
        "hyperext" to setOf(LOWER_BACK, GLUTES, HAMSTRINGS),
        "superman" to setOf(LOWER_BACK, GLUTES),
        "leg_curl" to setOf(HAMSTRINGS),
        "bridge_1leg" to setOf(HAMSTRINGS, GLUTES),
        "calf_1leg" to setOf(CALVES),
        "calf_seated" to setOf(CALVES),
        "side_plank" to setOf(CORE),
        "dead_bug" to setOf(CORE),
        "bird_dog" to setOf(CORE, LOWER_BACK),
        "burpee" to setOf(FULL_BODY),
        "run" to setOf(QUADS, HAMSTRINGS, CALVES),
        "hike" to setOf(QUADS, GLUTES, CALVES),
        "rower" to setOf(FULL_BODY, LATS),
        "rope" to setOf(CALVES),
        "stretch" to setOf(FULL_BODY),
    )

    /**
     * Partie vstavaných aktivít pred rozdelením chrbta (knižnica verzie 1). Existujúca inštalácia
     * dostane nové partie len tam, kde ich používateľ nezmenil.
     */
    private val musclesV1: Map<String, Set<Muscle>> = mapOf(
        "row1" to setOf(BACK, BICEPS),
        "reardelt" to setOf(SHOULDERS, BACK),
        "climb" to setOf(BACK, FOREARMS, BICEPS),
        "shrug" to setOf(BACK, FOREARMS),
        "pullup" to setOf(BACK, BICEPS, FOREARMS),
        "rower" to setOf(FULL_BODY, BACK),
    )

    /**
     * Vstavané aktivity (podľa názvu), ktorým treba v existujúcej inštalácii upraviť partie:
     * bez partií dostanú partie zo seedu a pôvodné „Chrbát“ sa rozdelí na časti chrbta.
     * Partie, ktoré si používateľ upravil sám, ostanú.
     */
    fun musclesForExisting(existing: List<Activity>, now: Long): List<Activity> {
        val byName = (activities + library).associateBy { it.name.lowercase() }
        return existing.mapNotNull { a ->
            val key = byName[a.name.trim().lowercase()]?.key ?: return@mapNotNull null
            val m = muscles[key].orEmpty()
            val outdated = a.muscles.isEmpty() || a.muscles == musclesV1[key]
            if (outdated && m.isNotEmpty() && m != a.muscles) a.copy(muscles = m, updatedAt = now) else null
        }
    }

    val trainings = listOf(
        T("sila_a", "🏋️", "Sila A", "Fitko",
            "Celé telo s jednoručkami, bez coru a bez mŕtveho ťahu. 3 série po 8–12 opakovaní, pauza 60–90 s. Rozcvička 5–10 min a 1–2 ľahké série prvého cviku.",
            listOf(I("goblet", SETS, ""), I("db_bench", SETS, ""), I("hipthrust", SETS, ""),
                I("ohp", SETS, ""), I("lunge", SETS, "na nohu"), I("french", SETS, ""))),
        T("plavanie_int", "🏊", "Plávanie – intervaly", "Plaváreň",
            "Kardio s vyššou intenzitou.",
            listOf(I("swim_int", "8–10× 100 m, pauza 30 s", ""))),
        T("lezenie", "🧗", "Lezenie", "Lezecká stena",
            "Zábava a sila úchopu a chrbta.",
            listOf(I("climb", "", ""))),
        T("sila_b", "💪", "Sila B", "Fitko",
            "Celé telo s jednoručkami, bez coru a bez mŕtveho ťahu. 3 série po 8–12 opakovaní, pauza 60–90 s. Striedaj so Silou A.",
            listOf(I("stepup", SETS, "na nohu"), I("row1", SETS, "na ruku"), I("bulgar", SETS, "na nohu"),
                I("reardelt", SETS, ""), I("calf", SETS, ""), I("curl", SETS, ""))),
        T("kruhovy", "🔁", "Kruhový tréning", "Fitko / lekcia",
            "Alternatíva k Sile B, keď sa ti nechce do fitka sám. Aspoň jeden ťažší silový tréning týždenne však ponechaj.",
            listOf(I("circuit", "podľa lekcie", ""))),
        T("bicykel", "🚴", "Dlhá jazda", "Vonku",
            "Pokojný objem. Cez lyžiarsky víkend ho nahraď lyžovačkou.",
            listOf(I("bike_long", "1,5–3 h", ""))),
        T("lyzovanie", "⛷️", "Lyžovačka", "Svah",
            "Freestyle deň.",
            listOf(I("ski", "", ""))),
        T("plavanie_easy", "🏊", "Plávanie – pokojné", "Plaváreň",
            "Voliteľné, regeneračné.",
            listOf(I("swim_easy", "30–45 min", ""))),
    )

    /** 0 = pondelok … 6 = nedeľa → (kľúč tréningu, poznámka). */
    val plan = mapOf(
        0 to ("sila_a" to ""),
        1 to ("plavanie_int" to ""),
        2 to ("lezenie" to ""),
        3 to ("sila_b" to "alebo kruhový tréning"),
        4 to (null to "Voľno"),
        5 to ("bicykel" to "alebo lyžovačka"),
        6 to ("plavanie_easy" to "voliteľné, inak voľno"),
    )

    val principles = """## Cieľ
- Tuk na bokoch a spodku brucha sa nedá spáliť cvičením týchto partií. Odchádza z celého tela, tento zvyčajne ako posledný.
- Funguje viac svalov a mierny kalorický deficit. Pokrok sleduj podľa **obvodu pása**, nie len podľa váhy.

## Sila
- Posledné 1–2 opakovania v sérii majú byť ťažké, ale stále v dobrej technike.
- Progresia: keď spravíš horný počet opakovaní vo všetkých sériách, pridaj váhu. Inak sa snaž o +1 opakovanie.
- Silové tréningy: 3 série po 8–12 opakovaní, pauza 60–90 s. Silu A a Silu B striedaj.
- Vždy so záťažou (jednoručky), bez mŕtveho ťahu. Core nerieš na silových, pokryje ho kruhový tréning.
- Kruhový tréning môže nahradiť Silu B, ale aspoň jeden tréning týždenne ostáva s ťažšou váhou.
- Príťahy na hrazde netreba, pokryje ich lezenie. Rozpažovanie v predklone vyvažuje ramená pri lezení.

## Kardio
- Väčšina kardia pokojným tempom (dá sa rozprávať), jedno intenzívnejšie za týždeň (intervaly v bazéne).
- Lyžiarsky deň nahrádza dlhú jazdu.

## Regenerácia
- Aspoň jeden úplne voľný deň.
- Keď je toho veľa, vynechaj pokojné plávanie, nie silu.
- Spánok 7–9 h. Bez neho progres v sile stojí.
"""

    data class Content(
        val activities: List<Activity>,
        val trainings: List<Training>,
        val items: List<TrainingItem>,
        val plan: List<PlanDay>,
    )

    /** Cviky z [library], ktorých názov (bez ohľadu na veľkosť písmen) ešte nie je v [existingNames]. */
    fun libraryActivities(existingNames: Collection<String> = emptyList()): List<Activity> {
        val taken = existingNames.map { it.trim().lowercase() }.toSet()
        return library.filter { it.name.lowercase() !in taken }.map {
            Activity(
                name = it.name, icon = it.icon, kind = it.kind, repUnit = it.unit,
                increment = it.increment, defaultTarget = it.target, description = it.description,
                muscles = muscles[it.key].orEmpty(),
            )
        }
    }

    /** Entity s novými UUID. */
    fun build(
        activities: List<A> = this.activities,
        trainings: List<T> = this.trainings,
        plan: Map<Int, Pair<String?, String>> = this.plan,
    ): Content {
        val actIds = activities.associate { it.key to newId() }
        val trIds = trainings.associate { it.key to newId() }
        return Content(
            activities = activities.map {
                Activity(
                    id = actIds.getValue(it.key), name = it.name, icon = it.icon, kind = it.kind, repUnit = it.unit,
                    increment = it.increment, defaultTarget = it.target, description = it.description,
                    muscles = muscles[it.key].orEmpty(),
                )
            },
            trainings = trainings.map {
                Training(id = trIds.getValue(it.key), name = it.name, icon = it.icon, venue = it.venue, description = it.description)
            },
            items = trainings.flatMap { t ->
                t.items.mapIndexed { pos, i ->
                    TrainingItem(
                        trainingId = trIds.getValue(t.key), activityId = actIds.getValue(i.activity),
                        position = pos, target = i.target, note = i.note,
                    )
                }
            },
            plan = plan.map { (day, v) -> PlanDay(day = day, trainingId = v.first?.let { trIds.getValue(it) }, note = v.second) },
        )
    }
}
