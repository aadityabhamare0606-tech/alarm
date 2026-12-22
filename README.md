# Daybreak — the alarm with one question a day

Android alarm clock (Kotlin + Jetpack Compose). You stop the alarm by answering one quick
question. The first alarm of the day uses the **Daily Question**: the same question for every
user in the world that day, Wordle-style, with a shareable result card.

## Build and run

1. Open this folder in **Android Studio** (latest stable). Let Gradle sync.
   - Needs JDK 17+ (Android Studio's bundled JDK is fine) and Android SDK 36.
   - If Studio suggests newer plugin or library versions, it's safe to accept.
2. Run on a real phone (alarms behave differently on emulators).
3. First launch: allow notifications, then open **Settings → Reliability check** and fix anything red.
4. Use **Edit alarm → Save & test in 10 seconds**, lock the phone and wait.
5. Answer the question. **30 seconds later** the wake-check notification appears
   (on test alarms only; real alarms use the delay in Settings, 2–5 min).
   Tap **I'm up** to stop it, or ignore it and the alarm rings again 90 seconds later.

## What's inside

| Feature | Where |
|---|---|
| Exact alarms via `setAlarmClock` (survives Doze, shows status-bar icon) | `alarm/AlarmScheduler.kt` |
| Re-schedules after reboot, app update, time and time-zone changes | `alarm/BootReceiver.kt` |
| Foreground ringing service: gentle volume ramp, sound switch after 2.5 min, "never silent" volume floor, 10-min timeout | `alarm/AlarmService.kt` |
| Full-screen alarm over the lock screen; back and volume keys locked | `ui/ring/RingActivity.kt` |
| **Daily world question** + share card | `data/QuestionBank.kt`, `share/ShareCard.kt` |
| **Quiet while you think**: alarm drops to 10% for 20 s on every tap | `AlarmService` `ACTION_QUIET` |
| Adaptive difficulty: two wrong answers → easier question | `ui/ring/RingScreen.kt` |
| **Wake check**: a few minutes after dismissing, tap "I'm up" or it rings again | `AlarmScheduler.scheduleWakeCheck` |
| **Sunrise reward**: the sky literally dawns as you answer | `RingScreen` + `LivingSky` |
| Morning card: score, streak count-up, "Did you know?" fact, share | `RingScreen.MorningContent` |
| **3D orbit of your day**: 24 h ring in perspective, live sun/moon, alarm beads; tilt or drag to spin | `ui/components/OrbitHero.kt` |
| **Living sky** background that matches the real time of day, with tilt parallax | `ui/components/LivingSky.kt` |
| 3D drum time picker with haptic ticks | `ui/edit/WheelPicker.kt` |
| Sleep-cycle wake suggestions ("going to sleep now?") | `HomeScreen.SleepNowCard` |
| One-tap power nap (10/20/30/45 min) | `AlarmRepository.createNap` |
| Skip next ring, vacation mode (pause repeating alarms) | Home card, Settings |
| Bedtime nudge 30 min before your sleep goal | `AlarmScheduler.scheduleBedtime` |
| Reliability doctor + phone-brand guides (Xiaomi, vivo, OPPO, Samsung…) | `ui/settings/Reliability.kt` |
| Insights: streaks, 7-day wake score chart, badges | `ui/insights/InsightsScreen.kt` |
| Home-screen widget: next alarm + streak | `widget/NextAlarmWidget.kt` |
| AdMob banner + rewarded "one more snooze", with Google consent (UMP) | `ads/Ads.kt` |

Questions live in `app/src/main/assets/questions.json` (117 to start). Format:
`{"id", "c" (category), "l" (level 0–2), "q", "o" (4 options), "a" (index of correct option), "f" (fact)}`.
Keep ids unique and add more over time — aim for 365+ so the Daily Question never repeats within a year.

## Before you publish on Google Play

- [ ] Replace the AdMob **test** ids: `admobAppId` in `app/build.gradle.kts`, and `BANNER_ID` / `REWARDED_ID` in `ads/Ads.kt`.
- [ ] Add `app-ads.txt` to your website.
- [ ] Change `applicationId` if you rename the app (the share link uses the package name).
- [ ] Play Console → App content:
  - **Exact alarm**: this is an alarm clock app, so `USE_EXACT_ALARM` is allowed.
  - **Full-screen intent**: declare "alarm" as the core use.
  - **Foreground service**: type `systemExempted`, used only while an alarm is ringing.
  - Data safety (AdMob collects device ids), privacy policy URL, "contains ads", target audience 13+.
- [ ] New personal developer account: run a **closed test with at least 12 testers for 14 days** before production.
- [ ] Test on Xiaomi, vivo, OPPO/realme and Samsung phones: alarm with the screen off, after a reboot, and with battery saver on.

## Ideas for v1.1

Friends mode ("wake up my friend" — needs a small server), topic packs (cricket, Bollywood,
Hindi), Hindi translation, "% of people who got today's question right", remove-ads purchase
(Play Billing).
