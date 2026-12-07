# Cvičko – server (original web version, future sync backend)

> **Not production, parked for later.** The main product is now the Android app (`shared/`, `androidApp/`).
> The web version stays in the repository as a working reference for the logic and the base of a future sync backend.
> It is not actively developed or deployed.

Personal training plan and log. Self-hosted in Docker, data in SQLite. On a phone it installs as an app (PWA). The user interface is in Slovak.

## Features

- **Workouts made of activities.** An activity is one self-contained exercise: a lift, swimming, climbing, cycling. A workout has a name, icon, venue and a list of activities with targets (e.g. `4×6–10`). Workouts can be freely composed and combined.
- **Weekly plan.** One workout per day. Training principles are editable in Markdown.
- **Logging the active workout.**
  - Strength: weight and reps (seconds for a plank).
  - Cardio: time, distance and effort 1–10.
  - Fun (climbing, skiing): time only.
- **Last performance and suggestion.** For every exercise you see what you did last time and a suggested next step. When you hit the top of the rep range in all sets, the app suggests adding weight (double progression).
- **Traffic-light calendar.** A month with the icon of every workout.
  - 🟢 done, 🟠 partly done, 🔴 not done.
  - A dashed ring marks a missed planned day, a faded icon what is coming up.
  - Tap a day to see the details exercise by exercise.
- **Progress.** A chart for every exercise (estimated 1RM from the best set; reps or seconds for bodyweight exercises) and for cardio (time, distance). Also body weight and waist, plus workout history.
- **Weekly Markdown report.** Contains progress, stagnation (3+ weeks without improvement), unchanged exercises, decline, cardio, body, planned exercises not done and a traffic-light summary.
  - Generated automatically (Monday 7:00 by default) with a notification via **ntfy** or **e-mail**.
  - Downloadable as `.md`.
- **Offline logging.** Sets logged without signal are stored on the phone and sent once the connection is back.

No external dependencies: Python 3.12 standard library and vanilla JS.

## Running

The app runs behind [Traefik](https://traefik.io), which obtains an HTTPS certificate from Let's Encrypt.

```bash
cp .env.example .env        # set at least APP_DOMAIN and ACME_EMAIL
mkdir -p data && sudo chown 1000 data
docker compose up -d --build
```

The app is served at `https://APP_DOMAIN`. On first start it is filled with the default plan (Strength A/B, swimming, climbing, cycling…).

Requirements: the domain's DNS record points to the server and ports 80 and 443 are open (port 80 is needed for the Let's Encrypt challenge and the redirect to HTTPS).

- `traefik/traefik.yml` – Traefik static configuration (entry points 80/443, redirect to HTTPS, Let's Encrypt via HTTP challenge, Docker provider). The `${...}` values are filled in from `.env` by `traefik/entrypoint.sh` at startup.
- Certificates are stored in the Docker volume `letsencrypt`.
- For testing, set `ACME_CA_SERVER` to the staging URL from `.env.example` to avoid Let's Encrypt rate limits. Before switching to the production CA, delete the volume: `docker compose down && docker volume rm server_letsencrypt`.
- If the server already has its own reverse proxy, leave out the `traefik` service and add `ports: ["8080:8080"]` to the app.

### Login

If the app is exposed to the internet, set `BASIC_AUTH_USER` and `BASIC_AUTH_PASS`, or use auth in the reverse proxy.

### Installing on a phone

- **Android (Chrome):** menu ⋮ → *Install app*.
- **iPhone (Safari):** Share → *Add to Home Screen*.

### Report notification

- **ntfy:** install the [ntfy](https://ntfy.sh) app on your phone and subscribe to a topic. Put `NTFY_URL=https://ntfy.sh/your-secret-topic` or the URL of your own ntfy server in `.env`, optionally also `NTFY_TOKEN`.
- **E-mail:** fill in `SMTP_*`. With a local Postfix, `SMTP_HOST`, `SMTP_PORT=25`, `SMTP_STARTTLS=0` and `SMTP_TO` are enough.

The Reports tab has a button for a test notification.

Set the report time with `REPORT_WEEKDAY` (0 = Monday … 6 = Sunday) and `REPORT_HOUR`. The report covers the week that is ending at that time: on Monday morning the previous week, on Sunday evening the current one.

## Traffic light – rules

| Kind | 🟢 | 🟠 | 🔴 |
|---|---|---|---|
| Strength (target `S×A–B`) | at least S sets with ≥ A reps and the weight did not drop since the last workout | at least half of the sets or a lower weight | fewer than half of the sets / not done |
| Cardio (target `30–45 min`, `1,5–3 h`, `8–10× 100 m`) | lower bound reached | ≥ 60 % | less / not done |
| Fun | logged | – | not done |

A workout as a whole takes the average of its activities. The logic is in `app/adherence.py`.

Missed days are counted from the date of first start. The calendar compares the past with the current plan (plan history is not stored).

## Development

```bash
python3 -m app.server                 # http://localhost:8080, DB in ./data
python3 -m unittest discover tests    # tests
```

Structure:

```
app/server.py      HTTP server, API, report scheduler
app/db.py          SQLite schema and migrations
app/seed.py        default plan, exercises and principles
app/adherence.py   traffic light and calendar
app/report.py      weekly report
app/notify.py      ntfy + SMTP
web/               frontend (PWA): index.html, app.js, style.css, sw.js
tests/             tests (unittest)
```

### API (selection)

| Method | Path | Description |
|---|---|---|
| GET | `/api/state` | activities, workouts, plan, principles, active workout |
| GET | `/api/calendar?from=&to=` | days with plan, workouts and traffic light |
| POST | `/api/sessions` | start a workout `{training_id, started_at?}` (`started_at` = backdated entry) |
| POST | `/api/entries` | log a set / cardio (idempotent via `client_id`) |
| POST | `/api/sessions/:id/finish` | finish a workout |
| GET | `/api/activities/:id/history` | chart data |
| POST | `/api/reports` | generate a report `{week_start?, notify?}` |
| GET | `/api/reports/:id.md` | download Markdown |

### Backup

Copy `data/trening.db` (e.g. `sqlite3 data/trening.db ".backup backup.db"`).
