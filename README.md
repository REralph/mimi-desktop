# Mimi — desktop

![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose-Desktop-4285F4?logo=jetpackcompose&logoColor=white)
![Windows](https://img.shields.io/badge/platform-Windows-0078D6?logo=windows&logoColor=white)
![Tests](https://img.shields.io/badge/tests-1712%20passing-brightgreen)
![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)

**Mimi** is a personal life-organiser made of two apps I designed and built: an [Android app](https://github.com/REralph/mimi-android-app) (habits,
calendar, tasks, gym log, dream journal) and this **Windows desktop companion**, which syncs with the
phone over home Wi-Fi and adds a big-screen calendar, a skin-care and supplements planner, a daily
Vitality score, and a job-application tracker that reads Gmail.

![Calendar page](docs/screenshots/calendar.png)

| Gym history | Job tracker (Gmail) |
|---|---|
| ![Gym page](docs/screenshots/gym.png) | ![Jobs page](docs/screenshots/jobs.png) |

*Screenshots are rendered from the app's built-in sample data (`gradlew renderPreviews`), not real records.*

## Try it (Windows 10/11, no install)

1. Download `Mimi-desktop-1.1.0-windows-x64.zip` from the [latest release](https://github.com/REralph/mimi-desktop/releases/latest)
   and unzip it. Java is included.
2. Double-click **`Start Mimi demo.bat`**. The app opens with invented sample data and a pretend phone,
   and nothing is read from or saved to your PC.

Windows may warn that the app isn't code-signed: click **More info** → **Run anyway**. `Mimi.exe` on its own
is the real app, which pairs with the Mimi phone app over Wi-Fi.

## Highlights

- **Phone ↔ PC sync with its own secure protocol.** The phone runs a small HTTP server and the PC
  polls it. Requests are signed with **HMAC-SHA256** (timestamp + nonce, so they can't be replayed),
  and responses are gzipped and encrypted with **AES-256-GCM** using keys derived from a 100-bit
  pairing key. Pairing is a **QR code** scan, and the PC finds the phone on the network by itself.
- **The phone is the source of truth.** Edits made on the PC (habits, events, tasks, dreams,
  skin-care choices) are sent as commands the phone validates and saves. Edits made while the phone
  is unreachable wait in an **offline outbox**, and timestamps settle conflicts (the later change wins).
- **Gmail integration (read-only OAuth)** that classifies application emails (applied, interview,
  offer, rejection) and merges them with job folders on disk into one status table.
- **Rules-based planners**: an evening skin-care plan that spaces out exfoliating nights and can use
  a UV forecast (Open-Meteo), and a supplements schedule checked against NHS/EFSA upper limits.
- **Vitality card**: every day is worth up to 100 points from supplements, skin care, repeating chores
  and habits (a streak earns more the longer it runs; a bad habit costs more the more it repeats), with a
  score over a chosen stretch (today, 3 days, a week, a month or more), plain-language "where I'm low"
  notes and a companion that reacts to how the days are going.
- **Kindle dashboard**: Mimi serves a small greyscale touch page to a Kindle on the same Wi-Fi, for
  ticking off habits, skin care and supplements, with live London bus times (TfL) and the rain forecast.
- **Diagnostics built in**: an activity log, a watchdog that records where the window froze, detection
  of runs that didn't close properly, and a log-report script, used to improve the app from real use.
- **Well tested**: 1,712 automated tests (unit and UI), plus **interop tests** that compile the phone's
  real link code and run the desktop client against it whenever the phone project sits next to this one,
  so the two sides can't drift apart.
- Custom dark "glass" UI in Compose Desktop with its own window frame, an emoji picker and a
  Reference mode that labels every UI section with a reference number.

## Tech stack

Kotlin 2.4 · Compose Multiplatform (Desktop) · Material 3 · kotlinx.serialization · Java HTTP client ·
javax.crypto (AES-GCM, HMAC) · ZXing (QR codes) · Gmail REST API with OAuth 2.0 · Gradle · jpackage (MSI)

The Android half (Kotlin, Jetpack Compose, Room, WorkManager) is
**[mimi-android-app](https://github.com/REralph/mimi-android-app)**.

## Build and run

Requires JDK 17+ on Windows.

```bash
gradlew run                 # start the app
gradlew run --args=--demo   # start it with sample data and a pretend phone (see DemoMode.kt)
gradlew test                # run the test suite
gradlew renderPreviews      # render every page to PNG with sample data (build/previews)
gradlew createDistributable # self-contained app folder with Mimi.exe (build/compose/binaries)
install.bat                 # build and install as "Mimi" with Desktop and Start-menu shortcuts
```

Without a paired phone the real app shows only the **Phone** page. Everything else needs a phone running
the Mimi Android app on the same Wi-Fi, or the demo mode.

## More

- **[User guide](docs/USER_GUIDE.md)**: every page and setting in detail.
- **[Mimi for Android](https://github.com/REralph/mimi-android-app)**: the phone half (Kotlin, Jetpack Compose, Room).

## Licence

[MIT](LICENSE) © 2026 Ralph Estrocio
