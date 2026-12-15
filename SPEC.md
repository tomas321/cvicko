# Cvičko – mobile app specification (Kotlin Multiplatform)

Personal training plan and log for **Android and iOS**. Data is stored locally on the phone. Sync with the server (`server/`) comes later, but the data model is ready for it now.

The working reference is the web version in `server/` (Python + vanilla JS). The traffic-light, report and suggestion logic is ported from it 1:1.

The app's user interface and content are in Slovak. Exact Slovak texts that the app must show are quoted below.

## Technologies

| Area | Choice |
|---|---|
| Language | Kotlin (shared code in `shared/`, `commonMain`) |
| UI | Compose Multiplatform (one UI for Android and iOS) |
| Navigation | Navigation Compose (multiplatform) |
| Database | Room KMP (SQLite) + KSP |
| Time | kotlinx-datetime, device time zone |
| Async | Coroutines + Flow |
| Charts | custom, Compose Canvas (no library) |
| Notifications | Android: WorkManager + local notification; iOS: UNUserNotificationCenter |
| Tests | kotlin.test in `commonTest` (traffic light, report, suggestions, target parsing) |
| CI | GitHub Actions: tests + debug APK (iOS build on a `macos` runner) |

Structure: `shared/` (domain, data, UI), `androidApp/`, `iosApp/` (Xcode project), `server/`.

## Data model (ready for sync)

Every table has:

- `id: String` – UUID (not autoincrement)
- `updatedAt: Long` – epoch ms of the last change
- `deleted: Boolean` – soft delete (tombstone)

Tables:

- **Activity** (an activity is one self-contained exercise: a lift, swimming, climbing…): name, icon (emoji), kind `strength | cardio | fun`, unit `reps | s`, weight increment (kg), default target, description, muscle areas (one or more of chest, back, shoulders, biceps, triceps, forearms, core, glutes, quads, hamstrings, calves, full body), archived.
- **Training**: name, icon, venue, description, archived.
- **TrainingItem**: trainingId, activityId, position, target (e.g. `4×6–10`, `30–45 min`, `8–10× 100 m`), note.
- **PlanDay**: day 0–6 (Mon–Sun), trainingId?, note.
- **Session** (a completed workout): trainingId?, copy of the workout name, start, end?, note.
- **Entry**: sessionId, activityId, time, weight?, reps/seconds?, duration min?, distance km?, effort 1–10?, note.
- **BodyMeasurement**: date, weight?, waist?
- **Report**: week start (unique), created, markdown, automatic.
- **Setting**: key → value (principles in Markdown, date of first start, last automatic report).

## Screens (bottom navigation)

1. **Today** (Dnes)
   - No active workout: today's workout from the plan with a Start button, choosing a different workout, a preview of tomorrow.
   - During a workout: activity cards.
     - Strength: last performance, suggestion, logged sets (deletable), weight + reps/seconds fields, a "+ Séria" button.
     - Cardio: time, distance, effort 1–10.
     - Fun: time only.
   - Also: adding an activity outside the plan, a note, Finish / Cancel.
2. **Calendar** (Kalendár)
   - Month grid with the workout icon and a traffic-light ring (🟢 🟠 🔴).
   - A workout in progress has a highlight colour.
   - A missed planned day has a dashed red ring, the future plan a faded icon.
   - Monthly counts and day details on tap (activity by activity, dot, target, what was done).
3. **Plan** (Plán): 7 days with a workout picker and a note; principles (Markdown, editable).
4. **Workouts** (Tréningy)
   - Toggle Workouts / Activities. The activity list shows muscle areas and can be filtered by one or more of them (an activity matches if it has any selected area).
   - Workout editor: name, icon (emoji picker), venue, description, activities with target and note, order ↑↓.
   - Activity editor (including muscle areas). Deleting an item that is in use only archives it.
5. **Progress** (Progres)
   - Body: weight and waist, charts, list of measurements.
   - Activity chart: strength = estimated 1RM (Epley) from the best set, without weight max reps or seconds; cardio = time and distance.
   - Workout history with a traffic-light dot.
6. **Reports** (Reporty): generate for last / this week, list, Markdown view, share/export `.md`, copy.

No timers. Dark and light theme following the system, lime accent colour (#C6F432).

## Rules

### Progression suggestion (double progression)

Based on the last workout with the given activity:

- If all sets at the top weight reached the upper rep bound and there are at least as many sets as the target prescribes → suggest weight + increment and the lower rep bound.
- Otherwise suggest the same weight and +1 rep (at most the upper bound).
- Without weight: +1 rep, for seconds +5 s.

### Traffic light (green / orange / red)

- **Strength** (target `S×A–B`):
  - 🟢 ≥ S sets with ≥ A reps and the top weight did not drop compared with the last workout.
  - 🟠 ≥ half of the sets, or a lower weight.
  - 🔴 otherwise, including when the activity was not done.
- **Cardio** (lower bound of the target in min, h or `N× 100 m` → km): 🟢 met, 🟠 ≥ 60 %, 🔴 less. Without a readable target any entry counts.
- **Fun**: 🟢 logged, 🔴 not.
- **Workout**: average of its activities (🟢 = 2, 🟠 = 1, 🔴 = 0): ≥ 1.67 green, ≥ 0.84 orange, otherwise red.
- **Missed day**: a planned day in the past without a workout, counted from the date of first start at the earliest.

### Weekly report (Markdown, brief, no filler)

- Header:
  - "Týždeň D. M. RRRR – D. M. RRRR (RRRR-Www)" (week, dates, ISO week).
  - Workouts "x z y plánovaných" (x of y planned) with a list (day, icon, name, dot).
  - Adherence: counts of 🟢 🟠 🔴 and missed days.
  - Body: the last measurement of the week and the change from the previous one.
- Sections (empty ones are left out):
  - **Progres** (progress): better than last week, possibly "osobné maximum" (personal best).
  - **Stagnácia** (stagnation): 3+ training weeks without a new best.
  - **Bez zmeny** (unchanged), **Pokles** (decline), **Prvý záznam** (first entry).
  - **Kardio a ostatné** (cardio and other): count, time, distance and the difference from last week, average effort.
  - **Nevykonané z plánu** (not done from the plan): strength and cardio from planned workouts without an entry.
- Automatically once a week (Monday 7:00 by default, configurable) for the week that is ending at that time, with a local notification "Report je pripravený" (the report is ready). No report is created on first start.

## Default content

Taken from `server/app/seed.py`: activities with icons, the workouts Swimming – intervals, Climbing, Circuit training, Long ride, Skiing, Swimming – easy, the weekly plan and the principles.

The strength workouts are new in the app (not from the server): always with dumbbells, no core (circuit training covers it), no deadlifts, 3×8–12, rest 60–90 s, A and B alternating.

- **Sila A** (Strength A): goblet squat, dumbbell bench press, single-dumbbell hip thrust, standing dumbbell overhead press, dumbbell lunges, dumbbell French press.
- **Sila B** (Strength B): dumbbell step-up onto a bench, one-arm dumbbell row, dumbbell Bulgarian split squat, bent-over dumbbell reverse fly, dumbbell calf raises, dumbbell biceps curl.

## Later

- Sync with `server/` via UUID, `updatedAt` and tombstones (last-write-wins).
- Home-screen widget with today's workout.
