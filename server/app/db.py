"""SQLite vrstva: schéma, migrácie a prvotné naplnenie plánom."""
import os
import sqlite3
import threading

from . import seed

DB_PATH = os.environ.get("DB_PATH", os.path.join(os.path.dirname(__file__), "..", "data", "trening.db"))

_local = threading.local()

SCHEMA = """
CREATE TABLE IF NOT EXISTS activities (
    id          INTEGER PRIMARY KEY,
    name        TEXT NOT NULL,
    kind        TEXT NOT NULL CHECK (kind IN ('strength', 'cardio', 'fun')),
    rep_unit    TEXT NOT NULL DEFAULT 'reps' CHECK (rep_unit IN ('reps', 's')),
    increment   REAL NOT NULL DEFAULT 2.5,
    default_target TEXT NOT NULL DEFAULT '',
    description TEXT NOT NULL DEFAULT '',
    icon        TEXT NOT NULL DEFAULT '',
    archived    INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS trainings (
    id          INTEGER PRIMARY KEY,
    name        TEXT NOT NULL,
    venue       TEXT NOT NULL DEFAULT '',
    description TEXT NOT NULL DEFAULT '',
    icon        TEXT NOT NULL DEFAULT '',
    archived    INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS training_items (
    id          INTEGER PRIMARY KEY,
    training_id INTEGER NOT NULL REFERENCES trainings(id) ON DELETE CASCADE,
    activity_id INTEGER NOT NULL REFERENCES activities(id),
    position    INTEGER NOT NULL,
    target      TEXT NOT NULL DEFAULT '',
    note        TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS plan (
    day         INTEGER PRIMARY KEY CHECK (day BETWEEN 0 AND 6),
    training_id INTEGER REFERENCES trainings(id) ON DELETE SET NULL,
    note        TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS sessions (
    id          INTEGER PRIMARY KEY,
    training_id INTEGER REFERENCES trainings(id) ON DELETE SET NULL,
    training_name TEXT NOT NULL,
    started_at  TEXT NOT NULL,
    finished_at TEXT,
    note        TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS entries (
    id           INTEGER PRIMARY KEY,
    session_id   INTEGER NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    activity_id  INTEGER NOT NULL REFERENCES activities(id),
    created_at   TEXT NOT NULL,
    weight       REAL,
    reps         REAL,
    duration_min REAL,
    distance_km  REAL,
    rpe          REAL,
    note         TEXT NOT NULL DEFAULT '',
    client_id    TEXT UNIQUE
);
CREATE INDEX IF NOT EXISTS idx_entries_activity ON entries(activity_id);
CREATE INDEX IF NOT EXISTS idx_entries_session ON entries(session_id);

CREATE TABLE IF NOT EXISTS body (
    id      INTEGER PRIMARY KEY,
    date    TEXT NOT NULL,
    weight  REAL,
    waist   REAL,
    note    TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS reports (
    id          INTEGER PRIMARY KEY,
    week_start  TEXT NOT NULL UNIQUE,
    created_at  TEXT NOT NULL,
    markdown    TEXT NOT NULL,
    auto        INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS settings (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
"""


def connect() -> sqlite3.Connection:
    conn = getattr(_local, "conn", None)
    if conn is None:
        os.makedirs(os.path.dirname(os.path.abspath(DB_PATH)), exist_ok=True)
        conn = sqlite3.connect(DB_PATH, timeout=10)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON")
        conn.execute("PRAGMA journal_mode = WAL")
        _local.conn = conn
    return conn


MIGRATIONS = [
    # (tabuľka, stĺpec, definícia) – pre databázy vytvorené staršou verziou
    ("activities", "icon", "TEXT NOT NULL DEFAULT ''"),
    ("trainings", "icon", "TEXT NOT NULL DEFAULT ''"),
]


def init() -> None:
    conn = connect()
    conn.executescript(SCHEMA)
    for table, col, definition in MIGRATIONS:
        cols = {r[1] for r in conn.execute(f"PRAGMA table_info({table})")}
        if col not in cols:
            conn.execute(f"ALTER TABLE {table} ADD COLUMN {col} {definition}")
    has_data = conn.execute("SELECT COUNT(*) FROM activities").fetchone()[0]
    if not has_data:
        seed.populate(conn)
    conn.commit()


def rows(sql: str, params=()) -> list[dict]:
    return [dict(r) for r in connect().execute(sql, params).fetchall()]


def row(sql: str, params=()) -> dict | None:
    r = connect().execute(sql, params).fetchone()
    return dict(r) if r else None


def execute(sql: str, params=()) -> int:
    conn = connect()
    cur = conn.execute(sql, params)
    conn.commit()
    return cur.lastrowid


def get_setting(key: str, default: str = "") -> str:
    r = row("SELECT value FROM settings WHERE key = ?", (key,))
    return r["value"] if r else default


def set_setting(key: str, value: str) -> None:
    execute(
        "INSERT INTO settings(key, value) VALUES(?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value",
        (key, value),
    )
