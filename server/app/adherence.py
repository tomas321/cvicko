"""Semafor dodržania plánu: zelená = splnené, oranžová = čiastočne, červená = nesplnené.

Sila:   cieľ "S×A–B" -> zelená, keď je aspoň S sérií s ≥ A opakovaniami a váha neklesla oproti minulému tréningu.
        Oranžová pri polovici sérií alebo pri nižšej váhe. Inak červená.
Kardio: cieľ v minútach/hodinách alebo "N× 100 m" -> zelená pri dosiahnutí spodnej hranice,
        oranžová od 60 %, inak červená. Bez čitateľného cieľa stačí záznam.
Zábava: zelená, keď je zapísaná.
"""
import math
import re
from datetime import date, timedelta

from . import db
from .timeutil import fmt_num

SCORE = {"green": 2, "orange": 1, "red": 0}


def parse_strength(target: str):
    m = re.search(r"(\d+)\s*[×x]\s*(\d+)(?:\s*[–-]\s*(\d+))?", target or "")
    if not m:
        return None
    return {"sets": int(m.group(1)), "min": int(m.group(2)), "max": int(m.group(3) or m.group(2))}


def parse_cardio(target: str):
    """Vráti {'minutes': x} alebo {'km': x} podľa spodnej hranice cieľa."""
    t = (target or "").replace(",", ".")
    m = re.search(r"(\d+)(?:\s*[–-]\s*\d+)?\s*[×x]\s*(\d+)\s*m\b", t)
    if m:
        return {"km": int(m.group(1)) * int(m.group(2)) / 1000}
    m = re.search(r"(\d+(?:\.\d+)?)(?:\s*[–-]\s*\d+(?:\.\d+)?)?\s*h\b", t)
    if m:
        return {"minutes": float(m.group(1)) * 60}
    m = re.search(r"(\d+(?:\.\d+)?)(?:\s*[–-]\s*\d+(?:\.\d+)?)?\s*min", t)
    if m:
        return {"minutes": float(m.group(1))}
    return None


def _ratio_status(value: float, goal: float) -> str:
    if value >= goal - 1e-9:
        return "green"
    return "orange" if value >= 0.6 * goal else "red"


def _set_txt(e, unit):
    if unit == "s":
        return f"{fmt_num(e['reps'], 0)} s"
    return f"{fmt_num(e['weight'])} kg × {fmt_num(e['reps'], 0)}" if e["weight"] else f"{fmt_num(e['reps'], 0)}"


def item_status(activity: dict, target: str, entries: list, prev_top_weight) -> dict:
    kind = activity["kind"]
    if not entries:
        return {"status": "red", "detail": "nevykonané"}

    if kind == "fun":
        return {"status": "green", "detail": f"{fmt_num(sum(e['duration_min'] or 0 for e in entries), 0)} min"}

    if kind == "cardio":
        dur = sum(e["duration_min"] or 0 for e in entries)
        dist = sum(e["distance_km"] or 0 for e in entries)
        detail = f"{fmt_num(dur, 0)} min" + (f" · {fmt_num(dist, 2)} km" if dist else "")
        goal = parse_cardio(target)
        if goal and "km" in goal and dist:
            status = _ratio_status(dist, goal["km"])
        elif goal and "minutes" in goal:
            status = _ratio_status(dur, goal["minutes"])
        else:
            status = "green"
        return {"status": status, "detail": detail + (f" (cieľ {target})" if target and status != "green" else "")}

    sets = [e for e in entries if e["reps"] is not None]
    unit = activity["rep_unit"]
    detail = ", ".join(_set_txt(e, unit) for e in sets)
    tg = parse_strength(target)
    top_w = max((e["weight"] or 0) for e in sets) if sets else 0
    weight_drop = bool(prev_top_weight and top_w and top_w < prev_top_weight - 1e-9)
    notes = []
    if tg:
        ok = sum(1 for e in sets if e["reps"] >= tg["min"])
        notes.append(f"{ok}/{tg['sets']} sérií v cieli")
        if ok >= tg["sets"]:
            status = "green"
        elif len(sets) >= math.ceil(tg["sets"] / 2):
            status = "orange"
        else:
            status = "red"
    else:
        status = "green"
    if weight_drop:
        notes.append(f"váha nižšia ako minule ({fmt_num(prev_top_weight)} kg)")
        if status == "green":
            status = "orange"
    return {"status": status, "detail": " · ".join(notes + [detail])}


def combine(statuses: list[str]) -> str:
    if not statuses:
        return "red"
    avg = sum(SCORE[s] for s in statuses) / len(statuses)
    return "green" if avg >= 1.67 else "orange" if avg >= 0.84 else "red"


def session_status(session: dict, activities: dict) -> dict:
    """session: riadok zo sessions. activities: {id: aktivita}. Vráti status a položky."""
    entries = db.rows("SELECT * FROM entries WHERE session_id = ? ORDER BY id", (session["id"],))
    items = []
    if session["training_id"]:
        items = db.rows(
            "SELECT activity_id, target FROM training_items WHERE training_id = ? ORDER BY position",
            (session["training_id"],),
        )
    known = {i["activity_id"] for i in items}
    for e in entries:
        if e["activity_id"] not in known:
            items.append({"activity_id": e["activity_id"], "target": ""})
            known.add(e["activity_id"])

    out = []
    for it in items:
        a = activities.get(it["activity_id"])
        if not a:
            continue
        target = it["target"] or a["default_target"]
        own = [e for e in entries if e["activity_id"] == a["id"]]
        prev_w = None
        if a["kind"] == "strength":
            r = db.row(
                """
                SELECT MAX(e.weight) AS w FROM entries e JOIN sessions s ON s.id = e.session_id
                WHERE e.activity_id = ? AND s.id = (
                    SELECT s2.id FROM sessions s2 JOIN entries e2 ON e2.session_id = s2.id
                    WHERE e2.activity_id = ? AND s2.started_at < ? ORDER BY s2.started_at DESC LIMIT 1)
                """,
                (a["id"], a["id"], session["started_at"]),
            )
            prev_w = r["w"] if r else None
        st = item_status(a, target, own, prev_w)
        out.append({"activity_id": a["id"], "name": a["name"], "icon": a["icon"], "target": target, **st})
    return {"status": combine([i["status"] for i in out]), "items": out}


def calendar(start: date, end: date, today: date) -> dict:
    activities = {a["id"]: a for a in db.rows("SELECT * FROM activities")}
    trainings = {t["id"]: t for t in db.rows("SELECT * FROM trainings")}
    plan = {p["day"]: p for p in db.rows("SELECT * FROM plan")}
    first_use = db.get_setting("start_date", today.isoformat())
    sessions = db.rows(
        "SELECT * FROM sessions WHERE started_at >= ? AND started_at < ? ORDER BY started_at",
        (start.isoformat(), (end + timedelta(days=1)).isoformat()),
    )
    by_day: dict[str, list] = {}
    for s in sessions:
        st = session_status(s, activities)
        t = trainings.get(s["training_id"]) or {}
        by_day.setdefault(s["started_at"][:10], []).append({
            "id": s["id"], "training_name": s["training_name"], "icon": t.get("icon") or "🏋️",
            "finished": bool(s["finished_at"]), "note": s["note"], **st,
        })

    days = {}
    d = start
    while d <= end:
        key = d.isoformat()
        p = plan.get(d.weekday())
        t = trainings.get(p["training_id"]) if p and p["training_id"] else None
        planned = {"training_id": t["id"], "name": t["name"], "icon": t["icon"], "venue": t["venue"],
                   "note": p["note"]} if t else None
        done = by_day.get(key, [])
        days[key] = {
            "planned": planned,
            "sessions": done,
            "missed": bool(planned and not done and key < today.isoformat() and key >= first_use),
        }
        d += timedelta(days=1)
    return {"days": days, "today": today.isoformat(), "start_date": first_use}
