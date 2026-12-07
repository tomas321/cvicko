package sk.cvicko.domain

import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import sk.cvicko.data.Seed
import sk.cvicko.data.Seed.A
import sk.cvicko.data.Seed.I
import sk.cvicko.data.Seed.T

/**
 * Prvotný obsah servera (`server/app/seed.py`). Testy reportu ho používajú,
 * aby sa výstup dal porovnať so serverom do znaku – appka má vlastný [Seed].
 */
object ServerSeed {
    val activities = listOf(
        A("drep", "🏋️", "Drep / goblet drep", Kind.STRENGTH, RepUnit.REPS, 2.5, "4×6–10",
            "Stehná rovnobežne so zemou alebo nižšie, kolená idú v smere špičiek."),
        A("bench", "🏋️", "Tlaky na lavici", Kind.STRENGTH, RepUnit.REPS, 2.5, "3×8–12",
            "Lopatky stiahnuté k sebe, činku spúšťaj na spodok hrudníka. Alternatíva: kliky."),
        A("bulgar", "🏋️", "Bulharský drep", Kind.STRENGTH, RepUnit.REPS, 2.0, "3×8–10",
            "Zadná noha na lavičke, váha na prednej päte. Opakovania na každú nohu."),
        A("row", "🏋️", "Príťahy činky v predklone", Kind.STRENGTH, RepUnit.REPS, 2.5, "3×10",
            "Rovný chrbát, ťahaj k pupku. Alternatíva: príťahy jednoručky o lavičku."),
        A("plank", "🧱", "Plank", Kind.STRENGTH, RepUnit.SECONDS, 0.0, "3×30–60",
            "Zadok stiahnutý, panva podsadená. Zapisuj sekundy."),
        A("deadbug", "🧱", "Dead bug", Kind.STRENGTH, RepUnit.REPS, 0.0, "3×10",
            "Spodný chrbát pritlačený k zemi. Opakovania na každú stranu."),
        A("hipthrust", "🏋️", "Hip thrust", Kind.STRENGTH, RepUnit.REPS, 5.0, "4×8–12",
            "Lopatky o lavičku, hore na 1 s zatni zadok, rebrá dole. Náhrada mŕtveho ťahu."),
        A("ohp", "🏋️", "Tlaky jednoručiek nad hlavu", Kind.STRENGTH, RepUnit.REPS, 2.0, "3×8–10",
            "V stoji, brucho spevnené, nepreháňaj sa v krížoch. Zapisuj váhu jednej jednoručky."),
        A("lateral", "🏋️", "Výpady do strany", Kind.STRENGTH, RepUnit.REPS, 2.0, "3×8",
            "S jednoručkou pred hrudníkom, zadok dozadu. Opakovania na každú stranu."),
        A("boxjump", "🦘", "Skoky na debnu", Kind.STRENGTH, RepUnit.REPS, 0.0, "4×5",
            "Výbušne hore, mäkký a tichý dopad, z debny schádzaj, neskáč dole. Príprava na dopady na lyžiach."),
        A("pallof", "🧱", "Pallof press", Kind.STRENGTH, RepUnit.REPS, 2.5, "3×10",
            "Kladka alebo guma z boku, tlač ruky pred seba a nedovoľ trupu sa otočiť. Na každú stranu."),
        A("extrot", "🏋️", "Vonkajšia rotácia ramena s gumou", Kind.STRENGTH, RepUnit.REPS, 0.0, "2×15",
            "Lakeť pri tele, pomaly. Protiváha k lezeniu."),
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

    val trainings = listOf(
        T("sila_a", "🏋️", "Sila A", "Fitko",
            "Celé telo s dôrazom na drep a tlak. Rozcvička 5–10 min (bicykel alebo veslo) a 2 ľahké série prvého cviku.",
            listOf(I("drep", "4×6–10", ""), I("bench", "3×8–12", ""), I("bulgar", "3×8–10", "na nohu"), I("row", "3×10", ""), I("plank", "3×30–60", "sekundy"), I("deadbug", "3×10", "na stranu"))),
        T("plavanie_int", "🏊", "Plávanie – intervaly", "Plaváreň",
            "Kardio s vyššou intenzitou.",
            listOf(I("swim_int", "8–10× 100 m, pauza 30 s", ""))),
        T("lezenie", "🧗", "Lezenie", "Lezecká stena",
            "Zábava a sila úchopu a chrbta.",
            listOf(I("climb", "", ""))),
        T("sila_b", "💪", "Sila B", "Fitko",
            "Zadný reťazec, ramená, výbušnosť a stabilita trupu. Bez mŕtveho ťahu.",
            listOf(I("hipthrust", "4×8–12", ""), I("ohp", "3×8–10", ""), I("lateral", "3×8", "na stranu"), I("boxjump", "4×5", "mäkký dopad"), I("pallof", "3×10", "na stranu"), I("extrot", "2×15", ""))),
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

    fun build(): Seed.Content = Seed.build(activities, trainings, plan)
}
