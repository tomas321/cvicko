"""Notifikácia o hotovom reporte: ntfy (push do mobilu) a/alebo e-mail cez SMTP."""
import logging
import os
import smtplib
import ssl
import urllib.parse
import urllib.request
from email.message import EmailMessage

log = logging.getLogger("notify")


def _env(name: str, default: str = "") -> str:
    return os.environ.get(name, default).strip()


def send_ntfy(title: str, message: str, click_url: str = "") -> bool:
    url = _env("NTFY_URL")
    if not url:
        return False
    # UTF-8 v hlavičkách ntfy nečíta spoľahlivo, preto parametre idú v query stringu
    params = {"title": title, "tags": "muscle", "markdown": "yes"}
    if click_url:
        params["click"] = click_url
    full_url = url + ("&" if "?" in url else "?") + urllib.parse.urlencode(params)
    headers = {}
    token = _env("NTFY_TOKEN")
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(full_url, data=message.encode("utf-8"), headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return 200 <= resp.status < 300
    except Exception as exc:  # notifikácia nesmie zhodiť report
        log.warning("ntfy zlyhalo: %s", exc)
        return False


def send_email(subject: str, body: str) -> bool:
    host, to = _env("SMTP_HOST"), _env("SMTP_TO")
    if not host or not to:
        return False
    msg = EmailMessage()
    msg["Subject"] = subject
    msg["From"] = _env("SMTP_FROM", f"trening@{host}")
    msg["To"] = to
    msg.set_content(body)
    port = int(_env("SMTP_PORT", "587"))
    try:
        if _env("SMTP_SSL") == "1":
            server = smtplib.SMTP_SSL(host, port, context=ssl.create_default_context(), timeout=20)
        else:
            server = smtplib.SMTP(host, port, timeout=20)
            if _env("SMTP_STARTTLS", "1") == "1":
                server.starttls(context=ssl.create_default_context())
        with server:
            if _env("SMTP_USER"):
                server.login(_env("SMTP_USER"), _env("SMTP_PASS"))
            server.send_message(msg)
        return True
    except Exception as exc:
        log.warning("SMTP zlyhalo: %s", exc)
        return False


def report_ready(report: dict) -> dict:
    app_url = _env("APP_URL").rstrip("/")
    title = report["markdown"].splitlines()[0].lstrip("# ").strip()
    link = f"{app_url}/#reporty/{report['id']}" if app_url else ""
    short = "Týždenný report je pripravený." + (f" [Otvoriť]({link})" if link else "")
    return {
        "ntfy": send_ntfy(f"Report: {title}", short, link),
        "email": send_email(f"Tréningový report – {title}", report["markdown"] + (f"\n{link}\n" if link else "")),
    }
