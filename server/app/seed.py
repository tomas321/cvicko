"""Prvotný obsah: aktivity, tréningy, týždenný plán a zásady."""
from .timeutil import today

ACTIVITIES = [
    # (kľúč, ikona, názov, druh, jednotka, prírastok kg, predvolený cieľ, popis)
    ("drep", "🏋️", "Drep / goblet drep", "strength", "reps", 2.5, "4×6–10",
     "Stehná rovnobežne so zemou alebo nižšie, kolená idú v smere špičiek."),
    ("bench", "🏋️", "Tlaky na lavici", "strength", "reps", 2.5, "3×8–12",
     "Lopatky stiahnuté k sebe, činku spúšťaj na spodok hrudníka. Alternatíva: kliky."),
    ("bulgar", "🏋️", "Bulharský drep", "strength", "reps", 2.0, "3×8–10",
     "Zadná noha na lavičke, váha na prednej päte. Opakovania na každú nohu."),
    ("row", "🏋️", "Príťahy činky v predklone", "strength", "reps", 2.5, "3×10",
     "Rovný chrbát, ťahaj k pupku. Alternatíva: príťahy jednoručky o lavičku."),
    ("plank", "🧱", "Plank", "strength", "s", 0, "3×30–60",
     "Zadok stiahnutý, panva podsadená. Zapisuj sekundy."),
    ("deadbug", "🧱", "Dead bug", "strength", "reps", 0, "3×10",
     "Spodný chrbát pritlačený k zemi. Opakovania na každú stranu."),
    ("hipthrust", "🏋️", "Hip thrust", "strength", "reps", 5.0, "4×8–12",
     "Lopatky o lavičku, hore na 1 s zatni zadok, rebrá dole. Náhrada mŕtveho ťahu."),
    ("ohp", "🏋️", "Tlaky jednoručiek nad hlavu", "strength", "reps", 2.0, "3×8–10",
     "V stoji, brucho spevnené, nepreháňaj sa v krížoch. Zapisuj váhu jednej jednoručky."),
    ("lateral", "🏋️", "Výpady do strany", "strength", "reps", 2.0, "3×8",
     "S jednoručkou pred hrudníkom, zadok dozadu. Opakovania na každú stranu."),
    ("boxjump", "🦘", "Skoky na debnu", "strength", "reps", 0, "4×5",
     "Výbušne hore, mäkký a tichý dopad, z debny schádzaj, neskáč dole. Príprava na dopady na lyžiach."),
    ("pallof", "🧱", "Pallof press", "strength", "reps", 2.5, "3×10",
     "Kladka alebo guma z boku, tlač ruky pred seba a nedovoľ trupu sa otočiť. Na každú stranu."),
    ("extrot", "🏋️", "Vonkajšia rotácia ramena s gumou", "strength", "reps", 0, "2×15",
     "Lakeť pri tele, pomaly. Protiváha k lezeniu."),
    ("swim_int", "🏊", "Plávanie – intervaly", "cardio", "reps", 0, "8–10× 100 m, pauza 30 s",
     "Rozplávanie 200 m, potom intervaly svižným tempom, na záver 100–200 m voľne."),
    ("swim_easy", "🏊", "Plávanie – pokojné", "cardio", "reps", 0, "30–45 min",
     "Tempo, pri ktorom by si vedel hovoriť. Regenerácia a objem."),
    ("bike_long", "🚴", "Bicykel – dlhá jazda", "cardio", "reps", 0, "1,5–3 h",
     "Pokojné tempo, dá sa rozprávať. V zime trenažér 60–90 min."),
    ("circuit", "🔁", "Kruhový tréning", "cardio", "reps", 0, "podľa lekcie",
     "Lekcia kruhového tréningu. Zapíš čas a náročnosť."),
    ("climb", "🧗", "Lezenie", "fun", "reps", 0, "",
     "Pre radosť. Zapisuje sa len čas."),
    ("ski", "⛷️", "Lyžovanie / freestyle", "fun", "reps", 0, "",
     "Lyžiarsky deň nahrádza dlhú jazdu na bicykli."),
]

TRAININGS = [
    # (kľúč, ikona, názov, miesto, popis, [(aktivita, cieľ, poznámka)])
    ("sila_a", "🏋️", "Sila A", "Fitko",
     "Celé telo s dôrazom na drep a tlak. Rozcvička 5–10 min (bicykel alebo veslo) a 2 ľahké série prvého cviku.",
     [("drep", "4×6–10", ""), ("bench", "3×8–12", ""), ("bulgar", "3×8–10", "na nohu"),
      ("row", "3×10", ""), ("plank", "3×30–60", "sekundy"), ("deadbug", "3×10", "na stranu")]),
    ("plavanie_int", "🏊", "Plávanie – intervaly", "Plaváreň", "Kardio s vyššou intenzitou.",
     [("swim_int", "8–10× 100 m, pauza 30 s", "")]),
    ("lezenie", "🧗", "Lezenie", "Lezecká stena", "Zábava a sila úchopu a chrbta.",
     [("climb", "", "")]),
    ("sila_b", "💪", "Sila B", "Fitko",
     "Zadný reťazec, ramená, výbušnosť a stabilita trupu. Bez mŕtveho ťahu.",
     [("hipthrust", "4×8–12", ""), ("ohp", "3×8–10", ""), ("lateral", "3×8", "na stranu"),
      ("boxjump", "4×5", "mäkký dopad"), ("pallof", "3×10", "na stranu"), ("extrot", "2×15", "")]),
    ("kruhovy", "🔁", "Kruhový tréning", "Fitko / lekcia",
     "Alternatíva k Sile B, keď sa ti nechce do fitka sám. Aspoň jeden ťažší silový tréning týždenne však ponechaj.",
     [("circuit", "podľa lekcie", "")]),
    ("bicykel", "🚴", "Dlhá jazda", "Vonku", "Pokojný objem. Cez lyžiarsky víkend ho nahraď lyžovačkou.",
     [("bike_long", "1,5–3 h", "")]),
    ("lyzovanie", "⛷️", "Lyžovačka", "Svah", "Freestyle deň.",
     [("ski", "", "")]),
    ("plavanie_easy", "🏊", "Plávanie – pokojné", "Plaváreň", "Voliteľné, regeneračné.",
     [("swim_easy", "30–45 min", "")]),
]

# 0 = pondelok ... 6 = nedeľa
PLAN = {
    0: ("sila_a", ""),
    1: ("plavanie_int", ""),
    2: ("lezenie", ""),
    3: ("sila_b", "alebo kruhový tréning"),
    4: (None, "Voľno"),
    5: ("bicykel", "alebo lyžovačka"),
    6: ("plavanie_easy", "voliteľné, inak voľno"),
}

PRINCIPLES = """## Cieľ
- Tuk na bokoch a spodku brucha sa nedá spáliť cvičením týchto partií. Odchádza z celého tela, tento zvyčajne ako posledný.
- Funguje viac svalov a mierny kalorický deficit. Pokrok sleduj podľa **obvodu pása**, nie len podľa váhy.

## Sila
- Posledné 1–2 opakovania v sérii majú byť ťažké, ale stále v dobrej technike.
- Progresia: keď spravíš horný počet opakovaní vo všetkých sériách, pridaj váhu. Inak sa snaž o +1 opakovanie.
- Pauza medzi sériami 1,5–3 min pri ťažkých cvikoch, 1 min pri doplnkových.
- Kruhový tréning môže nahradiť Silu B, ale aspoň jeden tréning týždenne ostáva s ťažšou váhou.
- Príťahy na hrazde netreba, pokryje ich lezenie. Vonkajšie rotácie ramena vyvažujú lezenie.

## Kardio
- Väčšina kardia pokojným tempom (dá sa rozprávať), jedno intenzívnejšie za týždeň (intervaly v bazéne).
- Lyžiarsky deň nahrádza dlhú jazdu.

## Regenerácia
- Aspoň jeden úplne voľný deň.
- Keď je toho veľa, vynechaj pokojné plávanie, nie silu.
- Spánok 7–9 h. Bez neho progres v sile stojí.
"""


def populate(conn) -> None:
    act_ids = {}
    for key, icon, name, kind, unit, inc, target, desc in ACTIVITIES:
        cur = conn.execute(
            "INSERT INTO activities(name, kind, rep_unit, increment, default_target, description, icon) "
            "VALUES (?,?,?,?,?,?,?)",
            (name, kind, unit, inc, target, desc, icon),
        )
        act_ids[key] = cur.lastrowid

    tr_ids = {}
    for key, icon, name, venue, desc, items in TRAININGS:
        cur = conn.execute(
            "INSERT INTO trainings(name, venue, description, icon) VALUES (?,?,?,?)", (name, venue, desc, icon)
        )
        tr_ids[key] = cur.lastrowid
        for pos, (akey, target, note) in enumerate(items):
            conn.execute(
                "INSERT INTO training_items(training_id, activity_id, position, target, note) VALUES (?,?,?,?,?)",
                (cur.lastrowid, act_ids[akey], pos, target, note),
            )

    for day, (tkey, note) in PLAN.items():
        conn.execute(
            "INSERT INTO plan(day, training_id, note) VALUES (?,?,?)",
            (day, tr_ids[tkey] if tkey else None, note),
        )

    conn.execute("INSERT INTO settings(key, value) VALUES ('principles', ?)", (PRINCIPLES,))
    conn.execute("INSERT INTO settings(key, value) VALUES ('start_date', ?)", (today().isoformat(),))
