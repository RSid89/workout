# Backlog: what we discussed last time

Ideas agreed on but tabled (updated January 1, 2027). When asked "what's next?", start here.

## Requested January 1, 2027 (do these first; not built yet)
1. **Remove "Log as planned".** Go back to how logging worked before: each round shows the reps with − / + and a **Log** button. Remove "Log something different" too.
2. **Export history** from the phone's History tab. It was never built; details are under "Export and share history" below.
3. **Add the six new exercise pictures.** They are in `next-update/pictures/`; copy them to `shared/src/main/assets/moves/` and set `images` in `program.json`:
   - `C_bss` Bulgarian Split Squat: `bulgarian_split_squat`
   - `D2_ball_ham_curl` Stability Ball Hamstring Curl: `ball_hamstring_curl`
   - `C2_good_mornings` Banded Good Mornings: `banded_good_morning`
   - `C_incline_curl` Incline Dumbbell Biceps Curl: `incline_curl`
   - `C_band_triceps` Overhead Band Triceps Extension: `band_overhead_triceps`
   - `A_goblet_squat` Heavy Goblet Squat: `goblet_squat` (replaces the sumo squat drawing)

   If the plan was edited on the phone, make sure the saved copy picks up the new pictures too.

## Next update (planned for early 2027)

### Export and share history (requested Dec 22, 2026)
From the phone's History tab, an **Export** button that creates and shares (Android share sheet: email, Drive, Messages, etc.):
- **Excel (.xlsx)**: a *Sets* sheet (date, workout, phase, exercise, round, reps, weight, goal, goal hit), a *Sessions* sheet (date, workout, finished, minutes, notes, rest-day activity) and a *Progress* sheet (best weight and total reps per exercise per session).
- **PDF report**: printable summary for a date range: streak, workouts done, weekly summaries, per-exercise weight charts, and a session-by-session log.
- **CSV**: plain backup of everything (also covers the "Backup" item below).
- Choose the range: this week, last 8 weeks, all time, or custom dates.

### Two people + iPhone (answers received Dec 22, 2026)
Answers: **separate plans**, **don't train at the same time**, **history not private**.
- **Profiles**: each person has their own plan, start date, history, streak, suggestions, charts and cycle summaries.
- **TV**: a "Who's training?" choice when the app opens (one person at a time, no side-by-side view). The menu can show either person's progress, since history isn't private.
- **Plans**: the second profile starts as a copy of the built-in plan; each plan is edited separately. The Android Plan tab gets a profile switch so either plan can be edited from there.
- **Phones**: each phone picks its profile once when pairing. Health Connect saves to the phone owner's own account.
- **iPhone**: a web page served by the TV app on home Wi-Fi (Safari › Add to Home Screen) for logging, timers, rest, history and charts. Plan editing stays in the Android app. No Apple Health and no vibration from a web page.
- **Export**: choose whose history to export.

## 6. Smaller nice-to-haves
- **Workout-day reminder** on the phone (e.g. Wednesday at a time you pick).
- **Exercise demos**: a QR code on the TV detail panel that opens a demo video on the phone.
- **Heart rate after a workout**: read the Fitbit Air's heart rate from Health Connect afterwards and show average HR and time in Zone 2 in History (live HR on the TV isn't practical; the Fitbit syncs periodically).
- **Backup**: export history to a CSV file, since it lives only on the two devices.

## Done in version 3.1 (January 2027)
- Corner window (confirmed working on the TV): the Google TV Streamer does support it. Choosing Workout TV on the home screen now brings it back to full screen, and the corner shows its own small layout.

## Done in version 3 (January 2027)
- New 4-day upper/lower plan; 7-day weeks from the start date with 4 workouts and 3 rest or mobility days.
- Move any day within its week, on the phone or the TV. Undone workouts carry forward.
- Exercise pictures on TV and phone, with a picture picker in the Plan tab.
- Log as planned: one tap per round.
- Google Health: set start time and length when finishing; workouts logged ahead save by themselves after they end. Waiting to hear whether this fixes the failed saves (the phone's Settings tab shows the last error).

## Done in version 2
1. Countdown and interval timers for timed items, shown on TV and phone.
2. Rest timer on the phone too, with vibration.
4. Progression made visible: phase of the 8-week roadmap, "move up" badges, end-of-cycle summaries.
5. Plan editor on the phone, synced to the TV.
