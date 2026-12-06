"""HTTP server bez externých závislostí: JSON API + statický frontend + plánovač reportov."""
import base64
import hmac
import json
import logging
import mimetypes
import os
import re
import threading
import time
from datetime import date, datetime, timedelta
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

from . import adherence, db, notify, report
from .timeutil import last_full_week_start, now, now_iso, today, week_start

log = logging.getLogger("trening")
WEB_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "web"))
AUTH_USER = os.environ.get("BASIC_AUTH_USER", "")
AUTH_PASS = os.environ.get("BASIC_AUTH_PASS", "")
PUBLIC_PATHS = ("/manifest.webmanifest", "/icons/", "/api/health")

mimetypes.add_type("application/manifest+json", ".webmanifest")
mimetypes.add_type("text/javascript", ".js")


class ApiError(Exception):
    def __init__(self, status: int, message: str):
        super().__init__(message)
        self.status = status
        self.message = message


ROUTES: list[tuple[str, re.Pattern, callable]] = []


def route(method: str, pattern: str):
    def deco(fn):
        ROUTES.append((method, re.compile("^" + pattern + "$"), fn))
        return fn

    return deco


# ---------- pomocné ----------

def _num(v, field: str, allow_none: bool = True):
    if v in (None, ""):
        if allow_none:
            return None
        raise ApiError(400, f"Chýba hodnota: {field}")
    try:
        return float(str(v).replace(",", "."))
    except ValueError:
        raise ApiError(400, f"Neplatné číslo: {field}")


def _text(body: dict, key: str, default: str = "", required: bool = False) -> str:
    v = body.get(key, default)
    v = "" if v is None else str(v).strip()
    if required and not v:
        raise ApiError(400, f"Chýba: {key}")
    return v


def _training(tid: int) -> dict:
    t = db.row("SELECT * FROM trainings WHERE id = ?", (tid,))
    if not t:
        raise ApiError(404, "Tréning neexistuje")
    t["items"] = db.rows(
        "SELECT id, activity_id, position, target, note FROM training_items WHERE training_id = ? ORDER BY position",
        (tid,),
    )
    return t


def _session_payload(sid: int) -> dict:
    s = db.row("SELECT * FROM sessions WHERE id = ?", (sid,))
    if not s:
        raise ApiError(404, "Tréning v zázname neexistuje")
    s["entries"] = db.rows("SELECT * FROM entries WHERE session_id = ? ORDER BY id", (sid,))
    items = []
    if s["training_id"]:
        items = db.rows(
            "SELECT activity_id, target, note FROM training_items WHERE training_id = ? ORDER BY position",
            (s["training_id"],),
        )
    known = {i["activity_id"] for i in items}
    for e in s["entries"]:  # aktivity pridané mimo šablóny tréningu
        if e["activity_id"] not in known:
            items.append({"activity_id": e["activity_id"], "target": "", "note": ""})
            known.add(e["activity_id"])
    s["items"] = items
    s["previous"] = {}
    for aid in known:
        prev = db.row(
            """
            SELECT s.id, s.started_at FROM sessions s JOIN entries e ON e.session_id = s.id
            WHERE e.activity_id = ? AND s.id != ? AND s.started_at <= ?
            ORDER BY s.started_at DESC LIMIT 1
            """,
            (aid, sid, s["started_at"]),
        )
        if prev:
            prev["entries"] = db.rows(
                "SELECT weight, reps, duration_min, distance_km, rpe, note FROM entries "
                "WHERE session_id = ? AND activity_id = ? ORDER BY id",
                (prev["id"], aid),
            )
            s["previous"][str(aid)] = prev
    return s


def _active_session_id() -> int | None:
    r = db.row("SELECT id FROM sessions WHERE finished_at IS NULL ORDER BY started_at DESC LIMIT 1")
    return r["id"] if r else None


def _config() -> dict:
    return {
        "ntfy": bool(os.environ.get("NTFY_URL")),
        "email": bool(os.environ.get("SMTP_HOST") and os.environ.get("SMTP_TO")),
        "report_auto": os.environ.get("REPORT_AUTO", "1") == "1",
        "report_weekday": int(os.environ.get("REPORT_WEEKDAY", "0")),
        "report_hour": int(os.environ.get("REPORT_HOUR", "7")),
    }


# ---------- stav ----------

@route("GET", r"/api/health")
def health(_q, _b):
    return {"ok": True, "time": now_iso()}


@route("GET", r"/api/state")
def state(_q, _b):
    trainings = db.rows("SELECT * FROM trainings ORDER BY archived, name")
    items = db.rows("SELECT id, training_id, activity_id, position, target, note FROM training_items ORDER BY position")
    by_t: dict[int, list] = {}
    for i in items:
        by_t.setdefault(i.pop("training_id"), []).append(i)
    for t in trainings:
        t["items"] = by_t.get(t["id"], [])
    active = _active_session_id()
    return {
        "activities": db.rows("SELECT * FROM activities ORDER BY archived, kind, name"),
        "trainings": trainings,
        "plan": db.rows("SELECT * FROM plan ORDER BY day"),
        "principles": db.get_setting("principles"),
        "active": _session_payload(active) if active else None,
        "today": today().isoformat(),
        "weekday": today().weekday(),
        "config": _config(),
    }


# ---------- aktivity (cviky) ----------

def _activity_fields(b: dict) -> tuple:
    kind = _text(b, "kind", "strength")
    if kind not in ("strength", "cardio", "fun"):
        raise ApiError(400, "Neplatný druh aktivity")
    unit = _text(b, "rep_unit", "reps")
    if unit not in ("reps", "s"):
        raise ApiError(400, "Neplatná jednotka")
    return (
        _text(b, "name", required=True), kind, unit,
        _num(b.get("increment", 2.5), "increment") or 0,
        _text(b, "default_target"), _text(b, "description"),
        _text(b, "icon")[:8], 1 if b.get("archived") else 0,
    )


@route("POST", r"/api/activities")
def activity_create(_q, b):
    aid = db.execute(
        "INSERT INTO activities(name, kind, rep_unit, increment, default_target, description, icon, archived) "
        "VALUES (?,?,?,?,?,?,?,?)",
        _activity_fields(b),
    )
    return db.row("SELECT * FROM activities WHERE id = ?", (aid,))


@route("PUT", r"/api/activities/(\d+)")
def activity_update(_q, b, aid):
    if not db.row("SELECT id FROM activities WHERE id = ?", (aid,)):
        raise ApiError(404, "Aktivita neexistuje")
    db.execute(
        "UPDATE activities SET name=?, kind=?, rep_unit=?, increment=?, default_target=?, description=?, icon=?, "
        "archived=? WHERE id = ?",
        (*_activity_fields(b), aid),
    )
    return db.row("SELECT * FROM activities WHERE id = ?", (aid,))


@route("DELETE", r"/api/activities/(\d+)")
def activity_delete(_q, _b, aid):
    used = db.row(
        "SELECT (SELECT COUNT(*) FROM entries WHERE activity_id = ?) + "
        "(SELECT COUNT(*) FROM training_items WHERE activity_id = ?) AS n",
        (aid, aid),
    )["n"]
    if used:
        db.execute("UPDATE activities SET archived = 1 WHERE id = ?", (aid,))
        return {"archived": True}
    db.execute("DELETE FROM activities WHERE id = ?", (aid,))
    return {"deleted": True}


@route("GET", r"/api/activities/(\d+)/history")
def activity_history(_q, _b, aid):
    a = db.row("SELECT * FROM activities WHERE id = ?", (aid,))
    if not a:
        raise ApiError(404, "Aktivita neexistuje")
    data = db.rows(
        """
        SELECT s.id AS session_id, s.started_at, e.weight, e.reps, e.duration_min, e.distance_km, e.rpe
        FROM entries e JOIN sessions s ON s.id = e.session_id
        WHERE e.activity_id = ? ORDER BY s.started_at, e.id
        """,
        (aid,),
    )
    out: dict[int, dict] = {}
    for r in data:
        p = out.setdefault(r["session_id"], {
            "session_id": r["session_id"], "date": r["started_at"][:10], "sets": [],
            "duration_min": 0, "distance_km": 0, "rpe": None,
        })
        if a["kind"] == "strength":
            if r["reps"] is not None:
                p["sets"].append({"weight": r["weight"], "reps": r["reps"]})
        else:
            p["duration_min"] += r["duration_min"] or 0
            p["distance_km"] += r["distance_km"] or 0
            if r["rpe"] is not None:
                p["rpe"] = r["rpe"]
    points = []
    for p in out.values():
        if a["kind"] == "strength":
            if not p["sets"]:
                continue
            best = max(p["sets"], key=lambda s: report.set_score(s["weight"], s["reps"], a["rep_unit"]))
            p["best"] = best
            p["score"] = round(report.set_score(best["weight"], best["reps"], a["rep_unit"]), 1)
            p["volume"] = round(sum((s["weight"] or 0) * (s["reps"] or 0) for s in p["sets"]), 1)
        points.append(p)
    return {"activity": a, "points": points}


# ---------- tréningy ----------

def _save_items(tid: int, items: list) -> None:
    db.execute("DELETE FROM training_items WHERE training_id = ?", (tid,))
    for pos, it in enumerate(items or []):
        aid = int(it.get("activity_id") or 0)
        if not db.row("SELECT id FROM activities WHERE id = ?", (aid,)):
            raise ApiError(400, "Neznáma aktivita v tréningu")
        db.execute(
            "INSERT INTO training_items(training_id, activity_id, position, target, note) VALUES (?,?,?,?,?)",
            (tid, aid, pos, _text(it, "target"), _text(it, "note")),
        )


@route("POST", r"/api/trainings")
def training_create(_q, b):
    tid = db.execute(
        "INSERT INTO trainings(name, venue, description, icon) VALUES (?,?,?,?)",
        (_text(b, "name", required=True), _text(b, "venue"), _text(b, "description"), _text(b, "icon")[:8]),
    )
    _save_items(tid, b.get("items"))
    return _training(tid)


@route("PUT", r"/api/trainings/(\d+)")
def training_update(_q, b, tid):
    _training(tid)
    db.execute(
        "UPDATE trainings SET name=?, venue=?, description=?, icon=?, archived=? WHERE id = ?",
        (_text(b, "name", required=True), _text(b, "venue"), _text(b, "description"), _text(b, "icon")[:8],
         1 if b.get("archived") else 0, tid),
    )
    if "items" in b:
        _save_items(tid, b["items"])
    return _training(tid)


@route("DELETE", r"/api/trainings/(\d+)")
def training_delete(_q, _b, tid):
    db.execute("UPDATE plan SET training_id = NULL WHERE training_id = ?", (tid,))
    if db.row("SELECT id FROM sessions WHERE training_id = ? LIMIT 1", (tid,)):
        db.execute("UPDATE trainings SET archived = 1 WHERE id = ?", (tid,))
        return {"archived": True}
    db.execute("DELETE FROM trainings WHERE id = ?", (tid,))
    return {"deleted": True}


# ---------- plán a zásady ----------

@route("PUT", r"/api/plan")
def plan_update(_q, b):
    for d in b.get("days", []):
        day = int(d["day"])
        if not 0 <= day <= 6:
            raise ApiError(400, "Neplatný deň")
        tid = d.get("training_id") or None
        db.execute(
            "INSERT INTO plan(day, training_id, note) VALUES (?,?,?) "
            "ON CONFLICT(day) DO UPDATE SET training_id = excluded.training_id, note = excluded.note",
            (day, tid, _text(d, "note")),
        )
    return db.rows("SELECT * FROM plan ORDER BY day")


@route("PUT", r"/api/principles")
def principles_update(_q, b):
    db.set_setting("principles", str(b.get("markdown", "")))
    return {"ok": True}


# ---------- zápis tréningov ----------

@route("POST", r"/api/sessions")
def session_start(_q, b):
    if _active_session_id():
        raise ApiError(409, "Už máš rozbehnutý tréning. Najprv ho ukonči.")
    t = _training(int(b.get("training_id") or 0))
    started = _text(b, "started_at") or now_iso()
    try:
        started = datetime.fromisoformat(started).replace(microsecond=0).isoformat()
    except ValueError:
        raise ApiError(400, "Neplatný dátum")
    sid = db.execute(
        "INSERT INTO sessions(training_id, training_name, started_at) VALUES (?,?,?)",
        (t["id"], t["name"], started),
    )
    return _session_payload(sid)


@route("GET", r"/api/sessions")
def session_list(q, _b):
    limit = min(int(q.get("limit", ["30"])[0]), 500)
    activities = {a["id"]: a for a in db.rows("SELECT * FROM activities")}
    out = db.rows(
        """
        SELECT s.*, COUNT(e.id) AS entry_count FROM sessions s
        LEFT JOIN entries e ON e.session_id = s.id
        GROUP BY s.id ORDER BY s.started_at DESC LIMIT ?
        """,
        (limit,),
    )
    for s in out:
        s["status"] = adherence.session_status(s, activities)["status"]
    return out


@route("GET", r"/api/calendar")
def calendar(q, _b):
    try:
        start = date.fromisoformat(q.get("from", [""])[0])
        end = date.fromisoformat(q.get("to", [""])[0])
    except ValueError:
        raise ApiError(400, "Zadaj from a to vo formáte RRRR-MM-DD")
    if end < start or (end - start).days > 120:
        raise ApiError(400, "Rozsah najviac 120 dní")
    return adherence.calendar(start, end, today())


@route("GET", r"/api/sessions/(\d+)")
def session_get(_q, _b, sid):
    return _session_payload(sid)


@route("POST", r"/api/sessions/(\d+)/finish")
def session_finish(_q, b, sid):
    _session_payload(sid)
    db.execute(
        "UPDATE sessions SET finished_at = COALESCE(finished_at, ?), note = ? WHERE id = ?",
        (now_iso(), _text(b, "note"), sid),
    )
    return _session_payload(sid)


@route("DELETE", r"/api/sessions/(\d+)")
def session_delete(_q, _b, sid):
    db.execute("DELETE FROM sessions WHERE id = ?", (sid,))
    return {"deleted": True}


@route("POST", r"/api/entries")
def entry_create(_q, b):
    client_id = _text(b, "client_id") or None
    if client_id:
        existing = db.row("SELECT * FROM entries WHERE client_id = ?", (client_id,))
        if existing:  # opakované odoslanie z offline fronty
            return existing
    sid = int(b.get("session_id") or 0)
    if not db.row("SELECT id FROM sessions WHERE id = ?", (sid,)):
        raise ApiError(404, "Tréning v zázname neexistuje")
    act = db.row("SELECT * FROM activities WHERE id = ?", (int(b.get("activity_id") or 0),))
    if not act:
        raise ApiError(400, "Neznáma aktivita")
    vals = {k: _num(b.get(k), k) for k in ("weight", "reps", "duration_min", "distance_km", "rpe")}
    if act["kind"] == "strength" and vals["reps"] is None:
        raise ApiError(400, "Zadaj počet opakovaní (alebo sekúnd)")
    if act["kind"] != "strength" and vals["duration_min"] is None:
        raise ApiError(400, "Zadaj čas v minútach")
    if vals["rpe"] is not None and not 1 <= vals["rpe"] <= 10:
        raise ApiError(400, "Náročnosť je 1–10")
    eid = db.execute(
        "INSERT INTO entries(session_id, activity_id, created_at, weight, reps, duration_min, distance_km, rpe, "
        "note, client_id) VALUES (?,?,?,?,?,?,?,?,?,?)",
        (sid, act["id"], _text(b, "created_at") or now_iso(), vals["weight"], vals["reps"],
         vals["duration_min"], vals["distance_km"], vals["rpe"], _text(b, "note"), client_id),
    )
    return db.row("SELECT * FROM entries WHERE id = ?", (eid,))


@route("DELETE", r"/api/entries/(\d+)")
def entry_delete(_q, _b, eid):
    db.execute("DELETE FROM entries WHERE id = ?", (eid,))
    return {"deleted": True}


# ---------- telo ----------

@route("GET", r"/api/body")
def body_list(_q, _b):
    return db.rows("SELECT * FROM body ORDER BY date, id")


@route("POST", r"/api/body")
def body_create(_q, b):
    d = _text(b, "date") or today().isoformat()
    try:
        date.fromisoformat(d)
    except ValueError:
        raise ApiError(400, "Neplatný dátum")
    w, waist = _num(b.get("weight"), "weight"), _num(b.get("waist"), "waist")
    if w is None and waist is None:
        raise ApiError(400, "Zadaj váhu alebo obvod pása")
    bid = db.execute("INSERT INTO body(date, weight, waist, note) VALUES (?,?,?,?)", (d, w, waist, _text(b, "note")))
    return db.row("SELECT * FROM body WHERE id = ?", (bid,))


@route("DELETE", r"/api/body/(\d+)")
def body_delete(_q, _b, bid):
    db.execute("DELETE FROM body WHERE id = ?", (bid,))
    return {"deleted": True}


# ---------- reporty ----------

@route("GET", r"/api/reports")
def report_list(_q, _b):
    return db.rows("SELECT id, week_start, created_at, auto FROM reports ORDER BY week_start DESC")


@route("POST", r"/api/reports")
def report_create(_q, b):
    ws = _text(b, "week_start")
    try:
        ws_date = week_start(date.fromisoformat(ws)) if ws else last_full_week_start()
    except ValueError:
        raise ApiError(400, "Neplatný dátum")
    rep = report.save(ws_date)
    if b.get("notify"):
        rep["notified"] = notify.report_ready(rep)
    return rep


@route("GET", r"/api/reports/(\d+)")
def report_get(_q, _b, rid):
    r = db.row("SELECT * FROM reports WHERE id = ?", (rid,))
    if not r:
        raise ApiError(404, "Report neexistuje")
    return r


@route("DELETE", r"/api/reports/(\d+)")
def report_delete(_q, _b, rid):
    db.execute("DELETE FROM reports WHERE id = ?", (rid,))
    return {"deleted": True}


@route("POST", r"/api/notify/test")
def notify_test(_q, _b):
    return {
        "ntfy": notify.send_ntfy("Tréning", "Testovacia notifikácia funguje."),
        "email": notify.send_email("Tréning – test", "Testovací e-mail funguje."),
        "config": _config(),
    }


# ---------- HTTP ----------

class Handler(BaseHTTPRequestHandler):
    server_version = "Trening/1.0"

    def log_message(self, fmt, *args):
        log.info("%s %s", self.address_string(), fmt % args)

    def _authorized(self, path: str) -> bool:
        if not AUTH_USER or path.startswith(PUBLIC_PATHS):
            return True
        header = self.headers.get("Authorization", "")
        if not header.startswith("Basic "):
            return False
        try:
            user, _, pw = base64.b64decode(header[6:]).decode("utf-8").partition(":")
        except Exception:
            return False
        return hmac.compare_digest(user, AUTH_USER) and hmac.compare_digest(pw, AUTH_PASS)

    def _send(self, status: int, body: bytes, ctype: str, extra: dict | None = None):
        self.send_response(status)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(body)

    def _json(self, status: int, payload):
        self._send(status, json.dumps(payload, ensure_ascii=False).encode("utf-8"),
                   "application/json; charset=utf-8", {"Cache-Control": "no-store"})

    def _handle(self):
        url = urlparse(self.path)
        if not self._authorized(url.path):
            return self._send(401, b"Unauthorized", "text/plain",
                              {"WWW-Authenticate": 'Basic realm="Trening", charset="UTF-8"'})
        if url.path.startswith("/api/"):
            return self._api(url)
        if self.command not in ("GET", "HEAD"):
            return self._json(405, {"error": "Method not allowed"})
        return self._static(url.path)

    def _api(self, url):
        m_rep = re.match(r"^/api/reports/(\d+)\.md$", url.path)
        if m_rep and self.command == "GET":
            r = db.row("SELECT * FROM reports WHERE id = ?", (int(m_rep.group(1)),))
            if not r:
                return self._json(404, {"error": "Report neexistuje"})
            return self._send(200, r["markdown"].encode("utf-8"), "text/markdown; charset=utf-8", {
                "Content-Disposition": f'attachment; filename="trening-report-{r["week_start"]}.md"'})
        for method, pattern, fn in ROUTES:
            if method != self.command:
                continue
            m = pattern.match(url.path)
            if not m:
                continue
            try:
                body = {}
                length = int(self.headers.get("Content-Length") or 0)
                if length:
                    body = json.loads(self.rfile.read(length).decode("utf-8") or "{}")
                result = fn(parse_qs(url.query), body, *(int(g) for g in m.groups()))
                return self._json(200, result)
            except ApiError as e:
                return self._json(e.status, {"error": e.message})
            except json.JSONDecodeError:
                return self._json(400, {"error": "Neplatný JSON"})
            except Exception:
                log.exception("Chyba API")
                return self._json(500, {"error": "Interná chyba servera"})
        return self._json(404, {"error": "Nenájdené"})

    def _static(self, path: str):
        if path in ("", "/"):
            path = "/index.html"
        full = os.path.abspath(os.path.join(WEB_DIR, path.lstrip("/")))
        if not full.startswith(WEB_DIR + os.sep) or not os.path.isfile(full):
            full = os.path.join(WEB_DIR, "index.html")
        ctype = mimetypes.guess_type(full)[0] or "application/octet-stream"
        if ctype.startswith("text/") or ctype.endswith(("json", "javascript")):
            ctype += "; charset=utf-8"
        with open(full, "rb") as f:
            data = f.read()
        extra = {"Cache-Control": "no-cache"}
        if full.endswith("sw.js"):
            extra["Service-Worker-Allowed"] = "/"
        self._send(200, data, ctype, extra)

    do_GET = do_POST = do_PUT = do_DELETE = do_HEAD = _handle


# ---------- plánovač týždenného reportu ----------

def scheduled_report_tick(current: datetime | None = None) -> dict | None:
    cfg = _config()
    if not cfg["report_auto"]:
        return None
    current = current or now()
    monday = week_start(current.date())
    scheduled = datetime.combine(monday + timedelta(days=cfg["report_weekday"]), datetime.min.time()) + timedelta(
        hours=cfg["report_hour"])
    if current < scheduled:
        return None
    # report pokrýva týždeň, ktorý sa v čase odoslania končí (Po ráno -> minulý, Ne večer -> aktuálny)
    target = week_start((scheduled - timedelta(hours=12)).date())
    last = db.get_setting("last_auto_report")
    if last == target.isoformat():
        return None
    if not last:  # prvé spustenie: neposielaj report za týždeň, keď appka ešte nebola
        db.set_setting("last_auto_report", target.isoformat())
        return None
    rep = report.save(target, auto=True)
    db.set_setting("last_auto_report", target.isoformat())
    rep["notified"] = notify.report_ready(rep)
    log.info("Automatický report za týždeň %s: %s", target, rep["notified"])
    return rep


def _scheduler_loop():
    while True:
        try:
            scheduled_report_tick()
        except Exception:
            log.exception("Plánovač reportu zlyhal")
        time.sleep(300)


def main():
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
    db.init()
    threading.Thread(target=_scheduler_loop, daemon=True).start()
    host, port = os.environ.get("HOST", "0.0.0.0"), int(os.environ.get("PORT", "8080"))
    log.info("Tréning beží na http://%s:%s (DB: %s)", host, port, os.path.abspath(db.DB_PATH))
    ThreadingHTTPServer((host, port), Handler).serve_forever()


if __name__ == "__main__":
    main()
