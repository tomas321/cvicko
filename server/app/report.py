"""Týždenný report v Markdowne: progres, stagnácia, bez zmeny, kardio, telesná váha."""
from collections import defaultdict
from datetime import date, datetime, timedelta

from . import adherence, db
from .timeutil import fmt_date, fmt_num, today, week_start as week_of

DAY_SHORT = ["Po", "Ut", "St", "Št", "Pi", "So", "Ne"]
LOOKBACK_WEEKS = 8
STAGNATION_WEEKS = 3


def set_score(weight, reps, unit: str) -> float:
    """Porovnávacie skóre série: odhad 1RM (Epley) pri váhe, inak opakovania/sekundy."""
    reps = reps or 0
    if unit == "reps" and weight and weight > 0:
        return weight * (1 + reps / 30)
    return float(reps)


def fmt_set(weight, reps, unit: str) -> str:
    if unit == "s":
        base = f"{fmt_num(reps, 0)} s"
        return f"{fmt_num(weight)} kg · {base}" if weight else base
    if weight and weight > 0:
        return f"{fmt_num(weight)} kg × {fmt_num(reps, 0)}"
    return f"{fmt_num(reps, 0)} opak."


def _delta(cur, prev, unit: str, digits: int = 1) -> str:
    if cur is None or prev is None:
        return ""
    d = round(cur - prev, digits)
    if d == 0:
        return " (=)"
    sign = "+" if d > 0 else "−"
    return f" ({sign}{fmt_num(abs(d), digits)}{unit})"


def _strength_section(entries, ws: date):
    by_act = defaultdict(lambda: defaultdict(list))
    meta = {}
    for e in entries:
        if e["kind"] != "strength" or e["reps"] is None:
            continue
        wk = week_of(datetime.fromisoformat(e["started_at"]).date())
        by_act[e["activity_id"]][wk].append(e)
        meta[e["activity_id"]] = e

    groups = {"progress": [], "stagnation": [], "same": [], "drop": [], "new": []}
    done_this_week = set()
    for aid, weeks in by_act.items():
        if ws not in weeks:
            continue
        done_this_week.add(aid)
        unit = meta[aid]["rep_unit"]
        name = meta[aid]["activity_name"]
        series = []  # (týždeň, skóre, najlepšia séria)
        for wk in sorted(weeks):
            best = max(weeks[wk], key=lambda x: set_score(x["weight"], x["reps"], unit))
            series.append((wk, set_score(best["weight"], best["reps"], unit), best))
        cur_wk, cur_score, cur_best = series[-1]
        cur_txt = fmt_set(cur_best["weight"], cur_best["reps"], unit)
        if len(series) == 1:
            groups["new"].append(f"- {name}: {cur_txt}")
            continue
        prev_best_set = series[-2][2]
        prev_txt = fmt_set(prev_best_set["weight"], prev_best_set["reps"], unit)
        # týždeň posledného osobného maxima
        last_pr_idx, running = 0, series[0][1]
        for i, (_, sc, _) in enumerate(series[1:], start=1):
            if sc > running + 1e-9:
                running, last_pr_idx = sc, i
        weeks_without_pr = len(series) - 1 - last_pr_idx
        prev_score = series[-2][1]
        if weeks_without_pr == 0:
            groups["progress"].append(f"- {name}: {cur_txt} (predtým {prev_txt}) — osobné maximum")
        elif weeks_without_pr >= STAGNATION_WEEKS - 1 and len(series) >= STAGNATION_WEEKS:
            pr_set = series[last_pr_idx][2]
            n = weeks_without_pr
            weeks_word = "týždeň" if n == 1 else "týždne" if n < 5 else "týždňov"
            groups["stagnation"].append(
                f"- {name}: {cur_txt}, maximum {fmt_set(pr_set['weight'], pr_set['reps'], unit)}, "
                f"{n} {weeks_word} bez zlepšenia"
            )
        elif cur_score > prev_score + 1e-9:
            groups["progress"].append(f"- {name}: {cur_txt} (predtým {prev_txt})")
        elif abs(cur_score - prev_score) < 1e-9:
            groups["same"].append(f"- {name}: {cur_txt}")
        else:
            groups["drop"].append(f"- {name}: {cur_txt} (predtým {prev_txt})")
    return groups, done_this_week


def _cardio_section(entries, ws: date):
    prev_ws = ws - timedelta(days=7)
    agg = defaultdict(lambda: {ws: None, prev_ws: None})
    names = {}
    for e in entries:
        if e["kind"] == "strength":
            continue
        wk = week_of(datetime.fromisoformat(e["started_at"]).date())
        if wk not in (ws, prev_ws):
            continue
        names[e["activity_id"]] = (e["activity_name"], e["kind"])
        slot = agg[e["activity_id"]][wk]
        if slot is None:
            slot = agg[e["activity_id"]][wk] = {"n": set(), "dur": 0.0, "dist": 0.0, "rpe": []}
        slot["n"].add(e["session_id"])
        slot["dur"] += e["duration_min"] or 0
        slot["dist"] += e["distance_km"] or 0
        if e["rpe"] is not None:
            slot["rpe"].append(e["rpe"])

    lines, done = [], set()
    for aid, weeks in agg.items():
        cur, prev = weeks[ws], weeks[prev_ws]
        if cur is None:
            continue
        done.add(aid)
        name, kind = names[aid]
        parts = [f"{len(cur['n'])}×", f"{fmt_num(cur['dur'], 0)} min"]
        if prev:
            parts[-1] += _delta(cur["dur"], prev["dur"], " min", 0)
        if kind == "cardio" and cur["dist"]:
            dist = f"{fmt_num(cur['dist'])} km"
            if prev and prev["dist"]:
                dist += _delta(cur["dist"], prev["dist"], " km")
            parts.append(dist)
        if kind == "cardio" and cur["rpe"]:
            parts.append(f"náročnosť Ø {fmt_num(sum(cur['rpe']) / len(cur['rpe']))}")
        lines.append(f"- {name}: " + " · ".join(parts))
    return lines, done


def _body_line(ws: date, we: date) -> str | None:
    cur = db.row(
        "SELECT * FROM body WHERE date >= ? AND date < ? ORDER BY date DESC, id DESC LIMIT 1",
        (ws.isoformat(), we.isoformat()),
    )
    prev = db.row(
        "SELECT * FROM body WHERE date < ? ORDER BY date DESC, id DESC LIMIT 1", (ws.isoformat(),)
    )
    if not cur and not prev:
        return None
    if not cur:
        return "**Telo:** tento týždeň bez merania"
    parts = []
    if cur["weight"] is not None:
        parts.append(f"váha {fmt_num(cur['weight'])} kg" + _delta(cur["weight"], prev and prev["weight"], " kg"))
    if cur["waist"] is not None:
        parts.append(f"pás {fmt_num(cur['waist'])} cm" + _delta(cur["waist"], prev and prev["waist"], " cm"))
    return "**Telo:** " + " · ".join(parts) if parts else None


def build(ws: date) -> str:
    we = ws + timedelta(days=7)
    lookback = ws - timedelta(weeks=LOOKBACK_WEEKS)
    entries = db.rows(
        """
        SELECT e.*, s.started_at, a.name AS activity_name, a.kind, a.rep_unit
        FROM entries e
        JOIN sessions s ON s.id = e.session_id
        JOIN activities a ON a.id = e.activity_id
        WHERE s.started_at >= ? AND s.started_at < ?
        """,
        (lookback.isoformat(), we.isoformat()),
    )
    sessions = db.rows(
        "SELECT * FROM sessions WHERE started_at >= ? AND started_at < ? ORDER BY started_at",
        (ws.isoformat(), we.isoformat()),
    )
    planned_days = db.rows("SELECT * FROM plan WHERE training_id IS NOT NULL")

    iso = ws.isocalendar()
    out = [f"# Týždeň {fmt_date(ws)} – {fmt_date(we - timedelta(days=1))} ({iso.year}-W{iso.week:02d})", ""]

    cal = adherence.calendar(ws, we - timedelta(days=1), today())
    dots = {"green": "🟢", "orange": "🟠", "red": "🔴"}
    counts = {"green": 0, "orange": 0, "red": 0}
    done = []
    for key, d in cal["days"].items():
        for s in d["sessions"]:
            if not s["finished"]:
                continue
            counts[s["status"]] += 1
            done.append(f"{DAY_SHORT[date.fromisoformat(key).weekday()]} {s['icon']} {s['training_name']} {dots[s['status']]}")
    out.append(f"**Tréningy:** {len(sessions)} z {len(planned_days)} plánovaných" + (f" — {' · '.join(done)}" if done else ""))
    out.append("")
    missed = sum(1 for d in cal["days"].values() if d["missed"])
    out.append(f"**Dodržanie:** 🟢 {counts['green']} · 🟠 {counts['orange']} · 🔴 {counts['red']}"
               + (f" · vynechané dni: {missed}" if missed else ""))
    out.append("")
    body = _body_line(ws, we)
    if body:
        out += [body, ""]

    groups, strength_done = _strength_section(entries, ws)
    cardio_lines, cardio_done = _cardio_section(entries, ws)

    sections = [
        ("Progres", groups["progress"]),
        (f"Stagnácia ({STAGNATION_WEEKS}+ týždne bez zlepšenia)", groups["stagnation"]),
        ("Bez zmeny", groups["same"]),
        ("Pokles", groups["drop"]),
        ("Prvý záznam", groups["new"]),
        ("Kardio a ostatné", cardio_lines),
    ]
    for title, lines in sections:
        if lines:
            out += [f"## {title}", *sorted(lines), ""]

    planned_acts = db.rows(
        """
        SELECT DISTINCT a.id, a.name FROM plan p
        JOIN training_items ti ON ti.training_id = p.training_id
        JOIN activities a ON a.id = ti.activity_id
        WHERE a.kind != 'fun' AND a.archived = 0
        """
    )
    missing = [a["name"] for a in planned_acts if a["id"] not in strength_done | cardio_done]
    if missing:
        out += ["## Nevykonané z plánu", *(f"- {n}" for n in sorted(missing)), ""]

    if not entries or not sessions:
        out += ["_Tento týždeň bez záznamov._", ""]
    return "\n".join(out).rstrip() + "\n"


def save(ws: date, auto: bool = False) -> dict:
    from .timeutil import now_iso

    md = build(ws)
    db.execute(
        """
        INSERT INTO reports(week_start, created_at, markdown, auto) VALUES (?,?,?,?)
        ON CONFLICT(week_start) DO UPDATE SET markdown = excluded.markdown, created_at = excluded.created_at
        """,
        (ws.isoformat(), now_iso(), md, int(auto)),
    )
    return db.row("SELECT * FROM reports WHERE week_start = ?", (ws.isoformat(),))
