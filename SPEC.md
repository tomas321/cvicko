# Cvičko – zadanie mobilnej appky (Kotlin Multiplatform)

Osobný tréningový plán a denník pre **Android a iOS**. Dáta sú uložené lokálne v telefóne. Sync so serverom (`server/`) sa doplní neskôr, dátový model je však naň pripravený už teraz.

Funkčný vzor je webová verzia v `server/` (Python + vanilla JS). Logika semaforu, reportov a návrhov sa preberá z nej 1:1.

## Technológie

| Oblasť | Voľba |
|---|---|
| Jazyk | Kotlin (spoločný kód v `shared/`, `commonMain`) |
| UI | Compose Multiplatform (jedno UI pre Android aj iOS) |
| Navigácia | Navigation Compose (multiplatform) |
| Databáza | Room KMP (SQLite) + KSP |
| Čas | kotlinx-datetime, časová zóna zariadenia |
| Asynchrónnosť | Coroutines + Flow |
| Grafy | vlastné, Compose Canvas (bez knižnice) |
| Notifikácie | Android: WorkManager + lokálna notifikácia; iOS: UNUserNotificationCenter |
| Testy | kotlin.test v `commonTest` (semafor, report, návrhy, parsovanie cieľov) |
| CI | GitHub Actions: testy + debug APK (iOS build na `macos` runneri) |

Štruktúra: `shared/` (doména, dáta, UI), `androidApp/`, `iosApp/` (Xcode projekt), `server/`.

## Dátový model (pripravený na sync)

Každá tabuľka má:

- `id: String` – UUID (nie autoincrement)
- `updatedAt: Long` – epoch ms poslednej zmeny
- `deleted: Boolean` – mäkké mazanie (tombstone)

Tabuľky:

- **Activity** (aktivita = jeden celistvý úkon: cvik, plávanie, lezenie…): názov, ikona (emoji), druh `strength | cardio | fun`, jednotka `reps | s`, prírastok váhy (kg), predvolený cieľ, popis, archivovaná.
- **Training**: názov, ikona, miesto, popis, archivovaný.
- **TrainingItem**: trainingId, activityId, poradie, cieľ (napr. `4×6–10`, `30–45 min`, `8–10× 100 m`), poznámka.
- **PlanDay**: deň 0–6 (Po–Ne), trainingId?, poznámka.
- **Session** (odcvičený tréning): trainingId?, kópia názvu tréningu, začiatok, koniec?, poznámka.
- **Entry**: sessionId, activityId, čas, váha?, opakovania/sekundy?, trvanie min?, vzdialenosť km?, náročnosť 1–10?, poznámka.
- **BodyMeasurement**: dátum, váha?, obvod pása?
- **Report**: začiatok týždňa (unikátny), vytvorené, markdown, automatický.
- **Setting**: kľúč → hodnota (zásady v Markdowne, dátum prvého spustenia, posledný automatický report).

## Obrazovky (spodná navigácia)

1. **Dnes**
   - Bez aktívneho tréningu: dnešný tréning z plánu a tlačidlo Začať, výber iného tréningu, náhľad na zajtrajšok.
   - Počas tréningu: karty aktivít.
     - Sila: minulý výkon, návrh, zapísané série (zmazateľné), polia váha + opakovania/sekundy, tlačidlo „+ Séria“.
     - Kardio: čas, vzdialenosť, náročnosť 1–10.
     - Zábava: len čas.
   - Ďalej: pridanie aktivity mimo plánu, poznámka, Ukončiť / Zrušiť.
2. **Kalendár**
   - Mesačná mriežka s ikonkou tréningu a semaforovým krúžkom (🟢 🟠 🔴).
   - Prebiehajúci tréning má zvýrazňujúcu farbu.
   - Vynechaný plánovaný deň má prerušovaný červený krúžok, budúci plán vyblednutú ikonku.
   - Mesačné počty a detail dňa po ťuknutí (aktivita po aktivite, bodka, cieľ, čo sa spravilo).
3. **Plán**: 7 dní s výberom tréningu a poznámkou; zásady (Markdown, upraviteľné).
4. **Tréningy**
   - Prepínač Tréningy / Aktivity.
   - Editor tréningu: názov, ikona (výber emoji), miesto, popis, aktivity s cieľom a poznámkou, poradie ↑↓.
   - Editor aktivity. Mazanie použitej položky ju len archivuje.
5. **Progres**
   - Telo: váha a pás, grafy, zoznam meraní.
   - Graf aktivity: sila = odhad 1RM (Epley) z najlepšej série, bez váhy max. opakovaní alebo sekúnd; kardio = čas a vzdialenosť.
   - História tréningov so semaforovou bodkou.
6. **Reporty**: vygenerovať za minulý / tento týždeň, zoznam, zobrazenie Markdownu, zdieľať/exportovať `.md`, kopírovať.

Bez časovačov. Tmavá aj svetlá téma podľa systému, akcentová farba limetková (#C6F432).

## Pravidlá

### Návrh progresie (dvojitá progresia)

Na základe posledného tréningu s danou aktivitou:

- Ak sú všetky série s najvyššou váhou na hornom počte opakovaní a sérií je aspoň toľko, koľko predpisuje cieľ → navrhni váhu + prírastok a spodný počet opakovaní.
- Inak navrhni tú istú váhu a +1 opakovanie (maximálne horná hranica).
- Bez váhy: +1 opakovanie, pri sekundách +5 s.

### Semafor (zelená / oranžová / červená)

- **Sila** (cieľ `S×A–B`):
  - 🟢 ≥ S sérií s ≥ A opakovaniami a najvyššia váha neklesla oproti minulému tréningu.
  - 🟠 ≥ polovica sérií alebo nižšia váha.
  - 🔴 inak, aj keď je aktivita nevykonaná.
- **Kardio** (spodná hranica cieľa v min, h alebo `N× 100 m` → km): 🟢 splnené, 🟠 ≥ 60 %, 🔴 menej. Bez čitateľného cieľa stačí záznam.
- **Zábava**: 🟢 zapísané, 🔴 nie.
- **Tréning**: priemer aktivít (🟢 = 2, 🟠 = 1, 🔴 = 0): ≥ 1,67 zelená, ≥ 0,84 oranžová, inak červená.
- **Vynechaný deň**: plánovaný deň v minulosti bez tréningu, najskôr od dátumu prvého spustenia.

### Týždenný report (Markdown, stručne, bez rečí)

- Hlavička:
  - „Týždeň D. M. RRRR – D. M. RRRR (RRRR-Www)“.
  - Tréningy „x z y plánovaných“ so zoznamom (deň, ikona, názov, bodka).
  - Dodržanie: počty 🟢 🟠 🔴 a vynechané dni.
  - Telo: posledné meranie týždňa a zmena oproti predchádzajúcemu.
- Sekcie (prázdne sa vynechajú):
  - **Progres**: lepšie ako minulý týždeň, prípadne „osobné maximum“.
  - **Stagnácia**: 3+ tréningové týždne bez nového maxima.
  - **Bez zmeny**, **Pokles**, **Prvý záznam**.
  - **Kardio a ostatné**: počet, čas, vzdialenosť a rozdiel oproti minulému týždňu, priemerná náročnosť.
  - **Nevykonané z plánu**: sila a kardio z plánovaných tréningov bez záznamu.
- Automaticky raz týždenne (predvolene pondelok 7:00, nastaviteľné) za týždeň, ktorý sa vtedy končí, s lokálnou notifikáciou „Report je pripravený“. Pri prvom spustení sa report nevytvára.

## Prvotný obsah

Prevziať zo `server/app/seed.py`: aktivity s ikonami, tréningy Sila A, Sila B (bez mŕtveho ťahu, s hip thrustom), Plávanie – intervaly, Lezenie, Kruhový tréning, Dlhá jazda, Lyžovačka, Plávanie – pokojné, týždenný plán a zásady.

## Neskôr

- Sync so `server/` cez UUID, `updatedAt` a tombstones (last-write-wins).
- Widget na ploche s dnešným tréningom.
