# Cvičko – server (pôvodná webová verzia, budúci sync backend)

Osobný tréningový plán a denník. Self-hosted v Dockeri, dáta v SQLite. Na mobile sa nainštaluje ako appka (PWA).

## Čo vie

- **Tréningy z aktivít.** Aktivita je jeden celistvý úkon: cvik, plávanie, lezenie, bicykel. Tréning má názov, ikonu, miesto a zoznam aktivít s cieľmi (napr. `4×6–10`). Tréningy sa dajú voľne skladať a kombinovať.
- **Plán týždňa.** Každý deň jeden tréning. Zásady sa dajú upravovať v Markdowne.
- **Zápis aktívneho tréningu.**
  - Sila: váha a opakovania (pri planku sekundy).
  - Kardio: čas, vzdialenosť a náročnosť 1–10.
  - Zábava (lezenie, lyže): len čas.
- **Minulý výkon a návrh.** Pri každom cviku vidíš, čo si dal minule, a návrh na ďalší krok. Keď spravíš horný počet opakovaní vo všetkých sériách, appka navrhne pridať váhu (dvojitá progresia).
- **Kalendár so semaforom.** Mesiac s ikonkou každého tréningu.
  - 🟢 splnené, 🟠 čiastočne, 🔴 nesplnené.
  - Prerušovaný krúžok znamená vynechaný plánovaný deň, vyblednutá ikonka to, čo ťa čaká.
  - Po ťuknutí na deň uvidíš detail cvik po cviku.
- **Progres.** Graf pre každý cvik (odhad 1RM z najlepšej série, pri cvikoch s vlastnou váhou opakovania alebo sekundy) a pre kardio (čas, vzdialenosť). Ďalej telesná váha a obvod pása, plus história tréningov.
- **Týždenný report v Markdowne.** Obsahuje progres, stagnáciu (3+ týždne bez zlepšenia), cviky bez zmeny, pokles, kardio, telo, nevykonané cviky z plánu a súhrn semaforu.
  - Generuje sa automaticky (predvolene v pondelok o 7:00) a pošle notifikáciu cez **ntfy** alebo **e-mail**.
  - Dá sa stiahnuť ako `.md`.
- **Offline zápis.** Série zapísané bez signálu sa uložia do mobilu a odošlú sa, keď sa pripojenie vráti.

Bez externých závislostí: Python 3.12 so štandardnou knižnicou a vanilla JS.

## Spustenie

```bash
cp .env.example .env        # uprav podľa seba
mkdir -p data && sudo chown 1000 data
docker compose up -d --build
```

Appka beží na `http://server:8080`. Pri prvom spustení sa naplní plánom (Sila A/B, plávanie, lezenie, bicykel…).

Za reverse proxy (Traefik, Nginx, Caddy) daj HTTPS. Bez HTTPS nefunguje inštalácia na mobil ani offline režim.

### Prihlásenie

Ak appka visí na internete, nastav `BASIC_AUTH_USER` a `BASIC_AUTH_PASS`, prípadne auth v reverse proxy.

### Inštalácia na mobil

- **Android (Chrome):** menu ⋮ → *Inštalovať aplikáciu*.
- **iPhone (Safari):** Zdieľať → *Pridať na plochu*.

### Notifikácia o reporte

- **ntfy:** v mobile si nainštaluj appku [ntfy](https://ntfy.sh) a prihlás sa na odber témy. Do `.env` daj `NTFY_URL=https://ntfy.sh/tvoja-tajna-tema` alebo URL vlastného ntfy servera, voliteľne aj `NTFY_TOKEN`.
- **E-mail:** vyplň `SMTP_*`. S lokálnym Postfixom stačí `SMTP_HOST`, `SMTP_PORT=25`, `SMTP_STARTTLS=0` a `SMTP_TO`.

V záložke Reporty je tlačidlo na testovaciu notifikáciu.

Čas reportu nastavíš cez `REPORT_WEEKDAY` (0 = pondelok … 6 = nedeľa) a `REPORT_HOUR`. Report pokrýva týždeň, ktorý sa v tom čase končí: v pondelok ráno minulý týždeň, v nedeľu večer aktuálny.

## Semafor – pravidlá

| Druh | 🟢 | 🟠 | 🔴 |
|---|---|---|---|
| Sila (cieľ `S×A–B`) | aspoň S sérií s ≥ A opak. a váha neklesla oproti minulému tréningu | aspoň polovica sérií alebo nižšia váha | menej ako polovica sérií / nevykonané |
| Kardio (cieľ `30–45 min`, `1,5–3 h`, `8–10× 100 m`) | dosiahnutá spodná hranica | ≥ 60 % | menej / nevykonané |
| Zábava | zapísané | – | nevykonané |

Tréning ako celok berie priemer svojich aktivít. Logika je v `app/adherence.py`.

Vynechané dni sa počítajú od dátumu prvého spustenia. Kalendár porovnáva minulosť s aktuálnym plánom (história plánu sa neukladá).

## Vývoj

```bash
python3 -m app.server                 # http://localhost:8080, DB v ./data
python3 -m unittest discover tests    # testy
```

Štruktúra:

```
app/server.py      HTTP server, API, plánovač reportu
app/db.py          schéma SQLite a migrácie
app/seed.py        prvotný plán, cviky a zásady
app/adherence.py   semafor a kalendár
app/report.py      týždenný report
app/notify.py      ntfy + SMTP
web/               frontend (PWA): index.html, app.js, style.css, sw.js
tests/             testy (unittest)
```

### API (výber)

| Metóda | Cesta | Popis |
|---|---|---|
| GET | `/api/state` | aktivity, tréningy, plán, zásady, aktívny tréning |
| GET | `/api/calendar?from=&to=` | dni s plánom, tréningami a semaforom |
| POST | `/api/sessions` | začať tréning `{training_id, started_at?}` (`started_at` = spätný zápis) |
| POST | `/api/entries` | zápis série / kardia (idempotentné cez `client_id`) |
| POST | `/api/sessions/:id/finish` | ukončiť tréning |
| GET | `/api/activities/:id/history` | dáta pre graf |
| POST | `/api/reports` | vygenerovať report `{week_start?, notify?}` |
| GET | `/api/reports/:id.md` | stiahnuť Markdown |

### Záloha

Stačí kopírovať `data/trening.db` (napr. `sqlite3 data/trening.db ".backup backup.db"`).

## Ďalšie kroky smerom k mobilnej appke

- Zabaliť frontend do [Capacitor](https://capacitorjs.com) a vydať ako Android/iOS appku. API už je oddelené.
- Natívne push notifikácie namiesto ntfy.
- Plne offline režim (štart a ukončenie tréningu bez signálu).
