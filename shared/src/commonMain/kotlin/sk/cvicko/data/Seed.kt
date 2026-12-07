package sk.cvicko.data

/**
 * Prvotný obsah appky. Kardio, zábava a plán sú prevzaté zo `server/app/seed.py`,
 * silové tréningy A/B sú nové: len jednoručky, bez coru (ten rieši kruhový tréning) a bez mŕtveho ťahu.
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
