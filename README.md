# ZenFlow

ZenFlow is a personal notebook for Android 8.0 and newer. Browse dates, open the focus timer and check off habits on one page. Near bedtime, Home offers an evening reflection.

## Books and the 90-day plan

Open **Study → Books** to add titles, authors, reading progress and notes. **Study → 90 Days** opens the technical mastery reader. Choose your private Mastery.json for offline access or open the original Notion page for live checklists. No Notion token is needed or stored by ZenFlow.

## A day in ZenFlow

| Destination | What to do |
| --- | --- |
| Home | Read the affirmation and word of the day. Tap **Focus Session** to configure the timer. Use the paired cards to check habits and tasks, record mood and log water. Tap the date to return to today. |
| Planner | Use Today for goals and time blocks. Open Upcoming for dated and undated tasks. Home and Planner share the same daily goals. |
| Study | Add a topic, plan focus blocks and start a session. Try two minutes on a low-energy day. Open Insights for the heatmap and weekly review. |
| Habits | Set daily, weekly or monthly repeats, routine tags and optional reminders. Use **All habits** to include habits due on other days. **Routine steps** opens ordered routines. |
| Journal | Write a dated reflection and check the save status. Near bedtime, use **End-of-day reset** to record a win and tomorrow’s first priority. |

The bottom bar opens Home, Planner, Study, Analytics and Finance. Tap the Habits heading for the full checklist or the Mood heading for Journal. The gear opens Settings. Set your bedtime under **Profile & daily rhythm**. Water is logged by date with an eight-glass reference.

**Focus Session** opens the timer without starting it. Use Stop to reset immediately. For a planned session with the topic filled in, start from Study.

### Lists and money

Open **Planner → Lists**. Inbox contains uncategorized to-dos. Make a tab for each shopping list or course. Use **Paste a list** for one item per line. Tap an item to move it, set a status or add a deadline. Removing a list moves its items to Inbox. Undated named items stay off Home. Items with deadlines also show up on the due date.

**Finance** records income and expenses locally. Pick a category, date and currency. Tap a transaction to edit or delete it. Net is income minus expenses for the displayed month, calculated separately for each currency. No bank access or exchange rates are involved.

### How much did you do?

Open **Habits → Add habit → Track by**, or edit an existing habit or routine step.

| Mode | Example | Tap the habit to… |
| --- | --- | --- |
| Check-off | Take vitamins | Check or uncheck as usual. Existing habits keep this mode. |
| Amount | Run, measured in km | Slide to 5, 10 or 7 on different days, or type a decimal such as 7.25. The usual amount is optional. |
| Timer | Meditate for 10 minutes | Start a countdown or enter minutes manually. Pause, resume, finish early or minimize the timer. |

Any positive amount counts. One entry per habit per date keeps the actual value and unit. Saving again replaces that date’s value. Tap a measured habit to see the last seven entries, change the selected day or clear it. Use Home’s date arrows to log a past day.

The timer records minutes on its start date. Reopen minimized or paused timers in Habits. Android can delay the background chime. Completed entries are included in backups. Finish or discard outstanding timers before restoring. Habit timers do not change focus sessions or study totals.

### What counts as study?

Start a session with a study topic selected. A two-minute session counts toward your study streak without filling a planned block. The weekly review separates extra blocks from completed targets. Revision reminders bring topics back after roughly 1, 3, 7 and 21 days.

## Privacy and recovery

The local database uses SQLCipher. Settings also offers a PIN and biometric unlock. Export a separate backup before changing devices or uninstalling.

1. Open **Home → Settings → Private backup**. Enter and repeat a password of at least 12 characters. Choose **Export encrypted backup** and store the `.zen` file somewhere safe. The password cannot be recovered.
2. To restore, finish or stop any active timer. Enter the password and choose **Preview backup**. Leave the password blank for readable JSON. The file limit is 32 MiB.
3. Check the preview before confirming. **Restore replaces local records.** Use **Preview previous local copy** to inspect the device’s recovery copy after a restore.

**Export readable JSON exposes financial records, journal entries and other personal data in plain text.** Keep these files private.

## Build and test

Open the repository root in Android Studio with JDK 17 and Android SDK Platform 35. For a command-line build, set `ANDROID_HOME` to the SDK directory. Use the included Gradle wrapper from the repository root.

```sh
bash gradlew testDebugUnitTest assembleDebug
```

On Windows, use `gradlew.bat testDebugUnitTest assembleDebug`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. With an emulator running or a USB debugging device connected, run `bash gradlew installDebug`.

Follow the [phone test guide](MANUAL_TEST.md) on a disposable profile for timer recovery, midnight rollover and backup restore. If signatures conflict, use another device or emulator to protect existing data.

## Integrations and limits

- Planner can read today's primary Google Calendar events on request. Enable the Google Calendar API and register an Android OAuth client for `com.zenflow.app` with the signing certificate’s SHA-1 fingerprint. Calendar write support is planned.
- Allow notifications for reminders and timer controls. Task reminder scheduling is hidden until delivery is supported.

For code ownership, storage rules and targeted tests, see the [ZenFlow project skill](.agents/skills/zenflow/SKILL.md).
