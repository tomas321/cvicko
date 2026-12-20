# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
Versions are released by pushing a `vX.Y.Z` (or `vX.Y.Z-rcN`) tag (see `RELEASE.md`); the notes of the
GitHub Release are taken from the matching section below.

Entries that matter only to development (build, CI, release workflow, tooling) go under
`### Internal`. The app's "Čo je nové" popup shows only the Added, Changed, Fixed, Removed
and Security entries; the GitHub Release notes show everything.

## [Unreleased]

### Added

- Library of 16 common exercises with short descriptions (dumbbell squat, incline press,
  barbell bench press, chest fly, lateral raise, shrugs, push-ups, pull-ups, dips, plank, burpees, running,
  hiking, rowing machine, jump rope, stretching). They are not part of any workout and
  can be added to one or logged outside the plan. Existing installs get them on the next
  start, skipping any activity whose name already exists.
- Muscle areas for activities (chest, back, shoulders, biceps, triceps, forearms, core,
  glutes, quads, hamstrings, calves, full body). The activity list shows them and can be
  filtered by one or more areas; the activity editor lets you pick them. Built-in
  activities come tagged, including on existing installs (database version 2).
- Empty-state guidance: with no workouts, the Today screen welcomes the user and offers
  "Vytvoriť prvý tréning" (or a free workout right away); with workouts but no weekly
  plan, it offers "Nastaviť plán". The Plan and Workouts screens explain what to do
  when there are no workouts yet.
- Change the workout of a calendar day (today or later): the day detail has a "Zmeniť"
  button with all workouts, "Voľno" and "Podľa plánu" (back to the weekly plan). Past
  days are read-only; changing one needs confirming a warning first. The
  choice is saved for that day only, shown on the Today screen, in reminders and in the
  weekly report, and changed days have a highlighted date (database version 3).
- Optional muscle coverage for strength workouts: a simple body figure (front and back)
  fills the muscle areas a workout trains. It is hidden behind "▸ Partie svalov" in the
  workout editor (planned areas), the live workout and the calendar day detail (logged
  sets), and the choice to show it is remembered. "Celé telo" activities tint the whole
  figure lightly. Trained areas are filled with green. The weekly report shows one
  combined figure for the week, colored by how many activities trained each area that
  week: green for 1–2 (balanced), green with red "burn" dots for 3 (a bit much), red for
  4 or more (too much, not enough variety); each activity counts once per workout, sets
  don't add up. A "Partie
  svalov" section lists trained areas (with activity and set counts) and areas without
  targeted training. The rest of the report still matches the server output.
- The back is split into four muscle areas: upper back (traps), lats, lower back and rear
  delts. "Celý chrbát" still exists and covers all four. Built-in back exercises are
  tagged with the precise area (rows: lats and upper back; pull-ups and climbing: lats;
  shrugs: upper back; reverse flyes: rear delts and upper back). On existing installs
  this applies only to built-in exercises whose areas were not changed by hand.
- 12 more exercises in the library, so every muscle area has at least three strength
  exercises: chest-supported dumbbell row, dumbbell pullover, band face pull, back
  extensions, superman, lying dumbbell leg curl, single-leg bridge with heel on the bench,
  single-leg calf raise, seated calf raise, side plank, dead bug and bird dog. Existing
  installs get them on the next start.
- "Čo je nové" popup: the first time the app opens after an update to a new minor or major
  version, it shows what's new since the last version you saw (for example everything
  from 1.1.0 to 1.2.0, including patch releases in between). Patch updates show no popup,
  and neither does a fresh install.

### Changed

- The calendar keeps its history: changing the weekly plan applies from today on, and
  past days keep the workout (or rest) they had, so they are not marked as missed (or
  un-missed) retroactively. The same applies when a workout in the plan is deleted.

- A fresh install starts with no workouts or weekly plan, only the built-in activities,
  the exercise library and the default principles. The Sila A/B program is no longer pre-loaded.
  Existing installs keep all their workouts and plans.

### Fixed

- Calendar: when the app was reopened on a later day, today was highlighted but the
  details below still showed the previously selected day. The calendar now opens on
  today (and its month) once the date has changed.

### Internal

- Release candidates no longer need their own changelog section: `scripts/release.sh`
  only checks that an `X.Y.Z-rcN` version is higher than the latest final release, and
  the pre-release notes are the [Unreleased] entries. Final releases still need a section.
- CHANGELOG.md is bundled into the app at build time for the "Čo je nové" popup, which
  shows only user-facing subsections and merges old release-candidate sections into
  their final release. Release candidate builds show no popup.

## [1.2.0-rc2] - 2026-12-09

Second release candidate for 1.2.0, with the same app changes as 1.2.0-rc1.

### Internal

- Release workflow: the release is created as a draft with the APK and published
  afterwards, because immutable releases accept no assets once published. This broke
  1.2.0-rc1.

## [1.2.0-rc1] - 2026-12-09

Release candidate for 1.2.0. Published without an APK: the repository uses immutable
releases and the workflow uploaded the APK after publishing, so use 1.2.0-rc2.

### Added

- Live workout: before the first set, the weight and reps fields are prefilled with the best
  set from the previous session of the same workout (highest weight, then most reps at that
  weight), with a "Minule najlepšie" hint to match or beat it.
- Off-plan workouts: picking a workout that is not today's plan asks for a friendly
  confirmation first. Once it is finished, the Today screen replaces the planned workout
  with a note that it is now missing, suggests moving it to another day (listing the free
  days of the coming week) and reminds you to rest.
- Live workout: an ⓘ button next to each activity opens its description and weight
  increment. Both can be edited there and are saved straight to the activity.
- Calendar: finished workouts can be edited (workout, date, start time, duration, note,
  sets and activities) and deleted, and a workout can be logged afterwards for any past
  day or today. A workout logged on the wrong day can be moved to the right one, which
  clears the day's "Vynechané" mark.
- Reminder notifications at 15:00 and 18:00 when today has a planned workout and no
  workout has been done or started yet (Android, WorkManager).

### Changed

- Activity editor: the title names the edited item ("Upraviť aktivitu: …"), "Prírastok
  váhy" is shown only for strength activities counted in reps, both it and "Predvolený
  cieľ" have hints, and "Popis" is a taller field with a floating label. The workout editor
  title names the workout too.
- Both editors use a compact icon picker: a button with the current icon that opens the
  icon grid in a dialog.
- Editors (workout, activity, training principles) have a new save pattern: a green
  floating ✓ button at the bottom right that stays in place while scrolling saves and
  closes the editor, a transparent ✕ at the top right cancels, and the system back button
  cancels too. The Uložiť/Späť buttons are gone. The training principles now open in their
  own editor screen.

### Fixed

- The keyboard no longer covers text fields: the screen content shrinks above the keyboard
  (edge-to-edge IME insets) and the bottom navigation bar hides while typing.

### Internal

- This changelog. The release workflow uses the section of the released version as the
  GitHub Release notes, and `scripts/release.sh` refuses to tag a version that has no
  section here.
- Release candidates: `scripts/release.sh` and the release workflow accept `X.Y.Z-rcN`
  versions, which are published as GitHub pre-releases. The `versionCode` is now
  (major·10000 + minor·100 + patch)·100 + N, or + 99 for a final release, so a final
  release installs over its candidates (1.2.0-rc1 → 1020001).
- CI also runs on `release/**` branches.

## [0.1.1] - 2026-12-07

First version published as an APK on GitHub Releases.

### Internal

- Compile and target Android API 37 (compileSdk 37.2), required by Compose 1.13,
  Navigation 2.10 and Material3 1.5.
- CI no longer builds the iOS app. The iOS code stays in the repository.
- Room 3 build: use the renamed `@ColumnTypeConverter(s)` annotations, which fixes the
  KSP `MissingType` error on `AppDatabase` that broke the 0.1.0 release build.

## [0.1.0] - 2026-12-07

Tagged but not published: the release build failed, so there is no 0.1.0 APK.

### Added

- Kotlin Multiplatform mobile app for Android and iOS (Compose Multiplatform UI, Room 3
  database, data stored locally on the phone). The UI and content are in Slovak.
- Sync-ready data model: UUID ids, `updatedAt` timestamps and soft-delete tombstones in
  every table.
- **Today** screen: today's workout from the plan with a Start button, choosing another
  workout, a preview of tomorrow; during a workout, cards per activity with the last
  performance, a progression suggestion and set logging (strength), time, distance and
  effort (cardio) or time only (fun); activities outside the plan, a note, Finish and
  Cancel.
- **Calendar** screen: month grid with workout icons and a traffic-light ring, a
  highlighted workout in progress, dashed red rings for missed planned days, faded icons
  for the future plan, monthly counts and day details.
- **Plan** screen: weekly plan (a workout and a note per day) and editable training
  principles in Markdown.
- **Workouts** screen: workout and activity editors with an emoji picker, targets, notes
  and ordering; items that are in use are archived instead of deleted.
- **Progress** screen: body weight and waist measurements with charts, activity charts
  (estimated 1RM by Epley for strength, time and distance for cardio) and workout
  history with traffic-light dots.
- **Reports** screen: weekly Markdown reports for this or last week, with share/export
  as `.md` and copy.
- Double-progression suggestions, traffic-light rating of activities and workouts, and
  missed-day detection, ported 1:1 from the web version.
- Automatic weekly report (Monday 7:00 by default, configurable) with a local
  notification: WorkManager on Android, a scheduled notification on iOS.
- Default content from the web version plus the new dumbbell-only strength workouts
  Sila A and Sila B.
- Dark and light theme following the system, with a lime accent colour.

### Internal

- Domain tests, including a check that the weekly report matches the web version's
  output character for character.
- CI workflow that runs the tests and builds a debug APK.
- Release workflow that builds a signed APK (ECDSA P-256 key) from a `vX.Y.Z` tag and
  attaches it to a GitHub Release, with `scripts/release.sh`,
  `scripts/android-keystore.sh` and `RELEASE.md`.
- The web version in `server/` (Python + SQLite, Docker) served behind Traefik with
  Let's Encrypt certificates. It is not production and is parked for later.

[Unreleased]: https://github.com/tomas321/cvicko/compare/v1.2.0-rc2...HEAD
[1.2.0-rc2]: https://github.com/tomas321/cvicko/compare/v1.2.0-rc1...v1.2.0-rc2
[1.2.0-rc1]: https://github.com/tomas321/cvicko/compare/v0.1.1...v1.2.0-rc1
[0.1.1]: https://github.com/tomas321/cvicko/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/tomas321/cvicko/releases/tag/v0.1.0
