# Workout TV

Two Android apps for the 3-week rotating full-body program:

- **Workout TV** (Google TV Streamer): the day's lineup, a big-text workout mode with a rest timer, the week at a glance, and streaks and progress charts.
- **Workout Log** (Pixel): log the reps and weight you actually did against each goal, add notes, log rest-day walks and mobility, and save finished workouts to Google Health through Health Connect.

The phone and TV talk directly over your home Wi-Fi, with no cloud account. The TV keeps the master copy of your history, and the phone keeps its own copy. If the TV app isn't open, the phone saves your logs and sends them next time it can reach the TV.

![TV today](screenshots/tv-1-today.png)
![TV workout mode](screenshots/tv-2-workout-mode.png)

---

## 1. Put the code on GitHub (Windows)

1. Install **GitHub Desktop** from https://desktop.github.com and sign in.
2. Unzip `workout-tv.zip` somewhere, for example `Documents\workout-tv`.
3. In GitHub Desktop: **File › Add local repository**, choose the `workout-tv` folder. When it says the folder isn't a repository, click **create a repository**, then **Create repository**.
4. Click **Publish repository**. **Untick "Keep this code private"** (the TV's Downloader app can only download from a public repo), then **Publish**.

## 2. Add the signing key as a secret (one time)

The signing key isn't stored in the repo, so it stays private even though the repo is public. Every build uses it, which is what lets updates install over the old version without wiping your history.

1. On github.com, open the repo › **Settings** › **Secrets and variables** › **Actions** › **New repository secret**.
2. Name: `KEYSTORE_BASE64`
3. Secret: open `KEYSTORE_BASE64.txt` (sent alongside the zip), copy **all** of its text, paste it in, and click **Add secret**.
4. Go to the **Actions** tab, open **Build apps**, and click **Run workflow** (the first run, triggered when you published, will have failed because the secret wasn't there yet). It takes about 5 minutes.

Keep `KEYSTORE_BASE64.txt` somewhere safe and don't commit it. If you lose it, future builds can't update the installed apps; you'd have to uninstall and reinstall, which wipes the TV's history.

Every push to `main` builds both apps and publishes a new release, and these links always point to the newest one:

- TV: `https://github.com/<your-username>/workout-tv/releases/latest/download/WorkoutTV-streamer.apk`
- Phone: `https://github.com/<your-username>/workout-tv/releases/latest/download/WorkoutLog-phone.apk`

## 3. Install

**Pixel:** open the phone link above in Chrome and tap the downloaded file. When Android asks, allow Chrome to **install unknown apps**, then tap **Install**.

**Google TV Streamer:**
1. Turn on developer mode: **Settings › System › About**, then click **Android TV OS build** 7 times.
2. Install **Downloader** (by AFTVnews) from the Play Store on the TV.
3. Allow it to install apps: **Settings › Apps › Security & restrictions › Unknown sources** › turn on **Downloader**.
4. Open Downloader, type the TV link above into the URL box, and click **Go**. When it finishes, click **Install**.

To update later, repeat step 4 with the same link. Downloader remembers it.

## 4. Pair them

1. Open **Workout TV**. Press **Back** to open the menu, then choose **Settings & pairing**. Note the 6-digit code.
2. On the phone: **Settings tab › Pairing code**, enter it and tap **Save code**.
3. The phone finds the TV automatically on the same Wi-Fi. If it doesn't (some routers block discovery), type the **TV address** shown on the TV screen into the phone and tap **Use this address**.
4. On the phone: **Settings › Allow Health Connect access**, so finished workouts show in Google Health.

## Using it

**TV remote:** Up/Down scrolls the lineup. OK or **Start workout mode** switches to big text, where Up/Down moves between blocks and OK starts or stops the rest timer. **Back** opens the menu (Today, Workout mode, This week, Streaks & progress, Settings). Keep the app open while you train and every round you log on the phone appears within a second or two.

**Phone:** pick the dumbbell weight (10–50 lb), adjust reps with − / +, and tap **Log** for each round. **Undo** removes the last round. Tap **Finish workout** at the end. The app saves the workout to Health Connect unless your Fitbit already recorded a workout at that time, so you don't get duplicates. Use the arrows at the top to log a day you missed.

**Weight suggestions:** once you hit the top of the rep range on every round, the next session suggests the next 10 lb step. Until then it suggests the same weight. For the fixed 20 lb kettlebell (or once you're at 50 lb), it suggests slowing the lowering or adding a pause instead.

## Changing the program

The whole schedule is in `shared/src/main/assets/program.json`: the workouts, exercises, rep ranges, rounds, rest times, rest-day activities, and which workout falls on which day in weeks 1–3. Edit it (or ask Claude to), commit and push in GitHub Desktop, and install the new build on both devices. History is kept by exercise id, so keep an exercise's `id` the same if you only change its reps or name.

The program start date can be changed in the phone's Settings without a rebuild.

## Project layout

```
shared/   schedule, models, sync merge, streak and suggestion logic (+ unit tests)
tv/       Google TV app (Compose, small HTTP server, mDNS advertising)
phone/    Pixel app (Compose, mDNS discovery, Health Connect)
.github/workflows/build.yml   builds both APKs and publishes a GitHub release
```
