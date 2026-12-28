---
name: zenflow
description: Use for ZenFlow Android changes, Compose UX, Room migrations, backup and timer recovery, tests or project documentation. Locate the relevant files before reading source.
---

# ZenFlow feature map

Check `git status -sb` first. Paths below start at `app/src/main/java/com/zenflow/app`. Read the row for the requested behavior, then search for the named symbol and its callers. Consult the root README for setup and MANUAL_TEST.md for phone checks. PROGRESS.md is historical.

## Where to start

| Change | Entry points and shared state |
| --- | --- |
| Navigation or lock | MainActivity gates access through ui/lock. ui/navigation/ZenFlowNav.kt owns Home, Planner, Study and Analytics, hoists shared Dashboard, Habits, Routines, Pomodoro and StudyPlan ViewModels, and pops back directly to Home without restoreState. Home card headings open Habits and Journal. The gear opens Settings. Keep a single slim floating bottom bar. |
| Home or Journal | ui/dashboard/DashboardScreen.kt contains both screens. DashboardViewModel owns dated drafts, timestamped mood check-ins, water logs and bedtime state. Keep paired cards for daily readings, compact scrollable habits (with vector stickers)/priority-sorted To do and mood (2×2 pastel check-in grid)/water (count, 8 dots, + 1 pill). Use the selected date for logs and tasks. Timed routines appear on Home for today once their showAtTime is reached, and their habits are omitted from the Habits card while active to avoid duplicates. Focus Session opens setup or returns to the timer. Stop resets directly. |
| Planner or tasks | ui/planner/DailyPlannerScreen.kt and DailyPlannerViewModel own Today; ui/majortodo/MajorTodoScreen.kt and MajorTodoViewModel own All & Upcoming. Shared `TaskEditorSheet` and `PlannerTaskCard` live in ui/majortodo/TaskEditorSheet.kt for Today, Undated, Daily, Weekly, Monthly, and Pick date tasks with priority highlighting/sorting, optional deadline, optional note, and optional time blocks. Check core/util/PlanningInput.kt (`priorityRank`, `validTaskSchedule`, `taskDueOn`, `formatTaskSchedule`) and ui/theme/TimeButton.kt for date and 24-hour time input. Preserve stored task reminders while delivery is unavailable. |
| Calendar | ui/planner/CalendarSection.kt requests access on tap. DailyPlannerViewModel and data/repository/GoogleCalendarRepository.kt load today’s primary calendar events into memory. Hide clears them. Access is read-only. See README for OAuth setup. |
| Habits or routines | Routine steps are habits: `HabitEntity` links to `routines` via nullable indexed `routineId` and `sortOrder` (no separate `routine_steps`/`routine_completions` tables). ui/habits/HabitsViewModel.kt supplies Home and Habits; ui/routines/RoutinesViewModel.kt observes and mutates `HabitDao` and `RoutineDao` for Home, Habits and Routines. Deleting a routine unlinks its habits via `deleteRoutineAndUnlinkHabits` without losing history. Shared cards/sheets and `CardOverflowMenu` live in ui/routines/RoutineComponents.kt. Vector stickers (`HabitStickerBadge`, auto-mapping legacy emojis) live in ui/habits/HabitStickers.kt. Habits shows expandable inline routines and avoids an “Other habits” heading. core/util/HabitSchedule.kt computes due dates and streaks. worker/HabitReminderWorker.kt handles WorkManager alerts. |
| Books and 90 Days | ui/library/LibrarySection.kt adds an entry under Study actions. BookDao owns the shelf independently of topic resources. Mastery.json is a private offline export. Keep it out of Git. |
| Study or reports | ui/study/StudyActions.kt starts planned sessions from Study with side-by-side Study plan and Free focus pills. StudyPlanViewModel handles plans and reviews. domain/study/StudyPlanCalculator.kt computes targets, revisions and weekly summaries. Study UI hides status tags (`not_started`/`in_progress`/`mastered`) while keeping the DB column intact. Separate extra blocks from targets. Two-minute sessions count toward streaks without completing a planned block. See ui/analytics and domain/analytics for broader reports. |
| Timer | ui/pomodoro/PomodoroViewModel.kt defines the singleton FocusEngine shared with FocusService.kt. Check core/util/TimerRecovery.kt for deadline recovery and AndroidManifest.xml for foreground service declarations. |
| Settings or backup | ui/settings/SettingsScreen.kt and SettingsViewModel.kt own password entry, file selection, preview and the local recovery copy. Follow data/repository/BackupRepository.kt, BackupFormat.kt and core/security/BackupCipher.kt for serialization and restore. |
| Visual design | ui/theme/Theme.kt and Components.kt define the warm paper, forest ink, shelf/plant accents, `notebookShadow`, `NotebookCard`, and `CHECK_IN_MOODS`. Check 48 dp touch targets and large text. |

## Preserve these behaviors

- Refresh dates with core/util/DayClock.kt. Bind each journal save to its original date, serialize writes and invalidate drafts after restore. Keep the reset inside Journal near bedtime.
- Persist the encrypted timer deadline and paused duration across process death. Reuse the session and period IDs when retrying. Log Pomodoro and study records in one transaction.
- For Room v12 changes, check data/local/entity/Entities.kt, data/local/dao, data/local/ZenFlowDatabase.kt and di/DatabaseModule.kt. v7 added `water_log`, v8 added `mood_checkins` (with `index_mood_checkins_dateIso`), v9 added `routines` (default Morning/Night seeded in `onCreate` and `MIGRATION_8_9`), v10 added `note`/`deadlineIso` to `daily_goals` and `note`/`schedule` to `major_todos`, and v11 merged `routine_steps`/`routine_completions` into `habits`/`habit_completions` (`routineId`, `sortOrder`, `index_habits_routineId`) and dropped the legacy step tables. v12 adds books. Preserve migrations and export schemas under app/schemas. Never discard encrypted data on a KeystoreManager failure.
- Use updateHabit for edits and Upsert for study topics to retain child records. Habit and recurring task schedules use daily, weekly:1,3 (ISO weekdays) or monthly:31 (clamped to month end); one-off major_todos use `once`. Tags are pipe-separated. Room v6 study_records stores targets, stop reasons and reflections.
- Backup schema 10 includes books (v10+) and dated `water` counts (v5+), timestamped `moodCheckIns` separate from journal entries (v6+), `customRoutines` metadata with optional `showAtTime` (v7+), task `note`/`deadlineIso`/`schedule` fields (v8+), and `habits.routineId`/`sortOrder` (v9+). Older backups preserve local water/mood logs, seed Morning/Night if needed, and migrate legacy v1–v8 routine steps into `habits`/`habit_completions`. Update both export and import for persisted changes. Validate before replacing data, preserve blocks and reminders on legacy imports, and keep encrypted export as the default. Check the 32 MiB limit in both directions.

## Verify changes

Run `bash gradlew testDebugUnitTest assembleDebug` from the repository root with Android SDK 35. For a focused run, use `bash gradlew testDebugUnitTest --tests '*RecoveryTest'`. Other suites include HabitScheduleTest, PlanningInputTest, StudyPlanTest, StudyActivityCalculatorTest and AnalyticsCalculatorTest.

Use MANUAL_TEST.md for device checks. Report which checks ran. Update this map when ownership changes and README.md when user workflows change.
