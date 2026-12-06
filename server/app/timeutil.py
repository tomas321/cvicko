"""Práca s lokálnym časom (TZ z prostredia, predvolene Europe/Bratislava)."""
import os
from datetime import date, datetime, timedelta

try:
    from zoneinfo import ZoneInfo

    TZ = ZoneInfo(os.environ.get("TZ", "Europe/Bratislava"))
except Exception:  # chýbajúce tzdata -> systémový lokálny čas
    TZ = None


def now() -> datetime:
    if TZ is None:
        return datetime.now().replace(microsecond=0)
    return datetime.now(TZ).replace(tzinfo=None, microsecond=0)


def now_iso() -> str:
    return now().isoformat()


def today() -> date:
    return now().date()


def week_start(d: date) -> date:
    return d - timedelta(days=d.weekday())


def last_full_week_start(ref: date | None = None) -> date:
    ref = ref or today()
    return week_start(ref) - timedelta(days=7)


def fmt_num(x, digits: int = 1) -> str:
    if x is None:
        return "–"
    x = round(float(x), digits)
    s = f"{x:.{digits}f}".rstrip("0").rstrip(".") if digits else str(int(x))
    return s.replace(".", ",")


def fmt_date(d: date) -> str:
    return f"{d.day}. {d.month}. {d.year}"
