"""Testy bez závislostí: python -m unittest discover tests"""
import json
import os
import tempfile
import threading
import unittest
import urllib.request
from datetime import date, datetime, timedelta

_tmp = tempfile.mkdtemp()
os.environ["DB_PATH"] = os.path.join(_tmp, "test.db")
os.environ["REPORT_AUTO"] = "1"
os.environ.pop("NTFY_URL", None)
os.environ.pop("SMTP_HOST", None)

from app import adherence, db, report, server  # noqa: E402

db.init()
WS = date(2026, 11, 30)  # pondelok testovaného týždňa


def act(name):
    return db.row("SELECT * FROM activities WHERE name = ?", (name,))


def tr(name):
    return db.row("SELECT * FROM trainings WHERE name = ?", (name,))


def add_session(training, day: date, sets=None, cardio=None):
    sid = db.execute(
        "INSERT INTO sessions(training_id, training_name, started_at, finished_at) VALUES (?,?,?,?)",
        (training["id"], training["name"], f"{day}T18:00:00", f"{day}T19:00:00"),
    )
    for aname, weight, reps in sets or []:
        db.execute(
            "INSERT INTO entries(session_id, activity_id, created_at, weight, reps) VALUES (?,?,?,?,?)",
            (sid, act(aname)["id"], f"{day}T18:10:00", weight, reps),
        )
    for aname, dur, dist, rpe in cardio or []:
        db.execute(
            "INSERT INTO entries(session_id, activity_id, created_at, duration_min, distance_km, rpe) VALUES (?,?,?,?,?,?)",
            (sid, act(aname)["id"], f"{day}T18:10:00", dur, dist, rpe),
        )
    return sid


def setUpModule():
    sila_a, sila_b, plav = tr("Sila A"), tr("Sila B"), tr("Plávanie – intervaly")
    weeks = [WS - timedelta(weeks=n) for n in (3, 2, 1, 0)]
    drep = [(80, 8), (80, 10), (82.5, 8), (82.5, 9)]          # progres
    bench = [(70, 8), (70, 8), (70, 8), (70, 8)]              # stagnácia
    row = [(60, 10), (60, 10), (60, 10), (60, 9)]             # pokles -> stagnácia (bez PR 3 týždne)
    plank = [(None, 45), (None, 50), (None, 55), (None, 55)]  # bez zmeny
    for i, ws in enumerate(weeks):
        add_session(sila_a, ws, [
            ("Drep / goblet drep", *drep[i]), ("Tlaky na lavici", *bench[i]),
            ("Príťahy činky v predklone", *row[i]), ("Plank", *plank[i]),
        ])
        add_session(plav, ws + timedelta(days=1), cardio=[("Plávanie – intervaly", 40 + i * 5, 1.8 + i * 0.2, 7)])
    add_session(sila_b, WS + timedelta(days=3), [("Hip thrust", 60, 12)])
    db.execute("INSERT INTO body(date, weight, waist) VALUES (?,?,?)", ((WS - timedelta(days=6)).isoformat(), 92, 98))
    db.execute("INSERT INTO body(date, weight, waist) VALUES (?,?,?)", ((WS + timedelta(days=6)).isoformat(), 91.4, 97))


class ReportTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.md = report.build(WS)

    def section(self, title):
        parts = self.md.split("## ")
        for p in parts:
            if p.startswith(title):
                return p
        return ""

    def test_header_and_body(self):
        self.assertIn("2026-W49", self.md)
        self.assertIn("**Tréningy:** 3 z 6", self.md)
        self.assertIn("váha 91,4 kg (−0,6 kg)", self.md)
        self.assertIn("pás 97 cm (−1 cm)", self.md)

    def test_categories(self):
        self.assertIn("Drep / goblet drep: 82,5 kg × 9", self.section("Progres"))
        self.assertIn("Tlaky na lavici", self.section("Stagnácia"))
        self.assertIn("Príťahy činky v predklone", self.section("Stagnácia"))
        self.assertIn("Plank: 55 s", self.section("Bez zmeny"))
        self.assertIn("Hip thrust: 60 kg × 12", self.section("Prvý záznam"))

    def test_cardio_and_missing(self):
        cardio = self.section("Kardio")
        self.assertIn("Plávanie – intervaly: 1× · 55 min (+5 min) · 2,4 km (+0,2 km) · náročnosť Ø 7", cardio)
        missing = self.section("Nevykonané")
        self.assertIn("Pallof press", missing)
        self.assertNotIn("Lezenie", missing)  # zábava sa nevyžaduje

    def test_scheduler(self):
        # prvé spustenie len nastaví značku
        self.assertIsNone(server.scheduled_report_tick(datetime(2026, 12, 7, 8, 0)))
        # ďalší pondelok po 7:00 vygeneruje report za predchádzajúci týždeň
        self.assertIsNone(server.scheduled_report_tick(datetime(2026, 12, 14, 6, 0)))
        rep = server.scheduled_report_tick(datetime(2026, 12, 14, 7, 5))
        self.assertEqual(rep["week_start"], "2026-12-07")
        self.assertIsNone(server.scheduled_report_tick(datetime(2026, 12, 14, 9, 0)))


class AdherenceTest(unittest.TestCase):
    def test_parse(self):
        self.assertEqual(adherence.parse_cardio("1,5–3 h"), {"minutes": 90})
        self.assertEqual(adherence.parse_cardio("30–45 min"), {"minutes": 30})
        self.assertEqual(adherence.parse_cardio("8–10× 100 m, pauza 30 s"), {"km": 0.8})
        self.assertEqual(adherence.parse_strength("4×6–10"), {"sets": 4, "min": 6, "max": 10})

    def test_strength_status(self):
        a = {"kind": "strength", "rep_unit": "reps"}
        e = lambda w, r: {"weight": w, "reps": r}
        full = [e(80, 8), e(80, 7), e(80, 6), e(80, 6)]
        self.assertEqual(adherence.item_status(a, "4×6–10", full, 80)["status"], "green")
        self.assertEqual(adherence.item_status(a, "4×6–10", full, 82.5)["status"], "orange")  # nižšia váha
        self.assertEqual(adherence.item_status(a, "4×6–10", full[:2], 80)["status"], "orange")
        self.assertEqual(adherence.item_status(a, "4×6–10", full[:1], 80)["status"], "red")
        self.assertEqual(adherence.item_status(a, "4×6–10", [], 80)["status"], "red")

    def test_cardio_status(self):
        a = {"kind": "cardio", "rep_unit": "reps"}
        e = lambda d, k=None: {"duration_min": d, "distance_km": k}
        self.assertEqual(adherence.item_status(a, "30–45 min", [e(35)], None)["status"], "green")
        self.assertEqual(adherence.item_status(a, "30–45 min", [e(20)], None)["status"], "orange")
        self.assertEqual(adherence.item_status(a, "1,5–3 h", [e(40)], None)["status"], "red")
        self.assertEqual(adherence.item_status(a, "8–10× 100 m", [e(40, 0.9)], None)["status"], "green")

    def test_calendar(self):
        db.set_setting("start_date", "2026-11-01")
        cal = adherence.calendar(WS, WS + timedelta(days=6), date(2026, 12, 6))
        mon, wed = cal["days"]["2026-11-30"], cal["days"]["2026-12-02"]
        self.assertEqual(mon["sessions"][0]["icon"], "🏋️")
        self.assertIn(mon["sessions"][0]["status"], ("green", "orange", "red"))
        self.assertTrue(wed["missed"])  # lezenie v pláne, nezapísané
        self.assertFalse(cal["days"]["2026-12-04"]["missed"])  # piatok voľno


class ApiTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.httpd = server.ThreadingHTTPServer(("127.0.0.1", 0), server.Handler)
        cls.base = f"http://127.0.0.1:{cls.httpd.server_address[1]}"
        threading.Thread(target=cls.httpd.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        cls.httpd.shutdown()

    def call(self, method, path, body=None):
        req = urllib.request.Request(
            self.base + path, method=method,
            data=json.dumps(body).encode() if body is not None else None,
            headers={"Content-Type": "application/json"},
        )
        try:
            with urllib.request.urlopen(req) as r:
                return r.status, json.loads(r.read())
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read())

    def test_flow(self):
        st, state = self.call("GET", "/api/state")
        self.assertEqual(st, 200)
        self.assertEqual(len(state["plan"]), 7)
        sila_a = next(t for t in state["trainings"] if t["name"] == "Sila A")

        st, sess = self.call("POST", "/api/sessions", {"training_id": sila_a["id"], "started_at": "2026-12-10T10:00:00"})
        self.assertEqual(st, 200)
        self.assertIn(str(act("Drep / goblet drep")["id"]), sess["previous"])  # minulý výkon
        st, _ = self.call("POST", "/api/sessions", {"training_id": sila_a["id"]})
        self.assertEqual(st, 409)

        drep = act("Drep / goblet drep")["id"]
        payload = {"session_id": sess["id"], "activity_id": drep, "weight": "85,5", "reps": 8, "client_id": "abc"}
        st, e1 = self.call("POST", "/api/entries", payload)
        self.assertEqual((st, e1["weight"]), (200, 85.5))
        st, e2 = self.call("POST", "/api/entries", payload)  # idempotentné
        self.assertEqual(e1["id"], e2["id"])
        st, err = self.call("POST", "/api/entries", {"session_id": sess["id"], "activity_id": drep, "weight": 80})
        self.assertEqual(st, 400)

        st, done = self.call("POST", f"/api/sessions/{sess['id']}/finish", {"note": "ok"})
        self.assertTrue(done["finished_at"])
        st, hist = self.call("GET", f"/api/activities/{drep}/history")
        self.assertEqual(hist["points"][-1]["best"]["weight"], 85.5)

        st, rep = self.call("POST", "/api/reports", {"week_start": "2026-12-02"})
        self.assertEqual(rep["week_start"], "2026-11-30")
        with urllib.request.urlopen(f"{self.base}/api/reports/{rep['id']}.md") as r:
            self.assertIn("text/markdown", r.headers["Content-Type"])

    def test_training_crud(self):
        bench = act("Tlaky na lavici")["id"]
        st, t = self.call("POST", "/api/trainings", {"name": "Test", "venue": "Fitko",
                                                       "items": [{"activity_id": bench, "target": "5×5"}]})
        self.assertEqual((st, t["items"][0]["target"]), (200, "5×5"))
        st, r = self.call("DELETE", f"/api/trainings/{t['id']}")
        self.assertTrue(r["deleted"])

    def test_static(self):
        with urllib.request.urlopen(self.base + "/") as r:
            self.assertIn(b"<title>", r.read())
        with urllib.request.urlopen(self.base + "/nieco/../../etc/passwd") as r:
            self.assertIn(b"<title>", r.read())


if __name__ == "__main__":
    unittest.main()
