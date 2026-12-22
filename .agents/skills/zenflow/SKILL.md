---
name: zenflow
description: Use when modifying ZenFlow Android features, Compose screens, storage, navigation or theme. Start here to locate relevant files.
---

# ZenFlow feature map

Start under app/src/main/java/com/zenflow/app. Check git status and use targeted searches for changed symbols. Read only the relevant screen and ViewModel in ui/<feature> first. PROGRESS.md is historical. Refresh this map when routing or ownership changes.

- MainActivity gates ui/navigation/ZenFlowNav.kt behind ui/lock PIN or biometrics. Bottom navigation on all widths covers Home, Planner, Study, Habits and Journal. Home profile opens analytics and settings. Habits links to routines.
- dashboard shares dated priorities with Planner Today and hosts Journal, evening mood and optional affirmation. Keep one next session and tappable due habits without counts. DayClock refreshes local dates. Planner Upcoming uses majortodo for dated and undated tasks. CalendarSection requests read-only access on tap. DailyPlannerViewModel and data/repository/GoogleCalendarRepository.kt load today’s primary calendar events into memory. Hide clears the list. Verify Google Calendar API and Android OAuth package and signing certificate configuration before device tests.
- habits groups by routine tag with due and all filters. DashboardViewModel serializes dated journal drafts. routines groups repeatable activities. study contains topics and TopicDetail. pomodoro shares a singleton FocusEngine with FocusService. Keep encrypted deadlines and pause state consistent with transactional session logging.
- analytics uses domain calculators. settings covers preferences and password-protected backups. BackupCipher wraps schema 4 JSON. BackupFormat validates before preview and restore. Keep legacy JSON import and device rollback. Check data/repository/BackupRepository.kt when changing persisted fields.
- For Room schema changes inspect Entities.kt, relevant DAOs, ZenFlowDatabase.kt and di/DatabaseModule.kt. Preserve migration paths and existing encrypted data if core/security/KeystoreManager.kt cannot load a key.
- Planner blocks and profile times use ui/theme/TimeButton.kt (24-hour time). See core/util/PlanningInput.kt and PlanningInputTest.kt for date and same-day block validation. Keep existing task reminders in storage until delivery is supported.
- HabitSchedule.kt determines due dates and scheduled streaks. Room v5 stores daily, weekly:1,3 (ISO weekdays) or monthly:31 (clamped to month end), pipe-separated routine tags and an optional local reminder. HabitReminderWorker uses WorkManager. Keep backup fields and scheduled metrics in sync. Use updateHabit for edits to preserve check-ins.
- Room v6 adds study_records for dated targets, stop reasons and weekly reflections. StudyPlanCalculator.kt computes planned blocks, revision dates and week summaries. StudyActions.kt is shared by Home and Study with the same timer ViewModel from ZenFlowNav. Keep StudyDao topic writes as Upsert to preserve child sessions. A two-minute focus keeps the study streak without counting as a planned block.
- Style A uses warm cream, forest green and subtle shelf and plant accents. Prefer ui/theme/Theme.kt and Components.kt. Keep controls legible and touch targets at least 48 dp.

Run bash gradlew testDebugUnitTest assembleDebug with Android SDK 35. Check affected flows on device, including back navigation and large text.
