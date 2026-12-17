# DumbKaiju

**`[MONARCH-TERM v1.0]`** — *Minimalist Kaiju Dumb Phone Launcher & Pixel Watch 3 Suite*

[![CI Build](https://img.shields.io/github/actions/workflow/status/bigknoxy/dumbkaiju/ci.yml?label=CI%20Build&style=flat-square&color=33FF33&labelColor=000000)](https://github.com/bigknoxy/dumbkaiju/actions)
[![Latest Release](https://img.shields.io/github/v/release/bigknoxy/dumbkaiju?label=Latest%20Release&style=flat-square&color=FFB000&labelColor=000000)](https://github.com/bigknoxy/dumbkaiju/releases/latest)
[![GitHub Pages](https://img.shields.io/badge/Docs-GitHub%20Pages-33FF33?style=flat-square&labelColor=000000)](https://bigknoxy.github.io/dumbkaiju/)
[![Android SDK 35](https://img.shields.io/badge/Android-SDK%2035%20%7C%20WFF%20v2-FFFFFF?style=flat-square&labelColor=0A0A0A)](https://developer.android.com/training/wearables/wff)

**Live Landing Page & Interactive Docs:** **[https://bigknoxy.github.io/dumbkaiju/](https://bigknoxy.github.io/dumbkaiju/)**

DumbKaiju turns your existing Android phone and Pixel Watch 3 into an intentional, distraction-free tactical terminal. It pairs a Jetpack Compose dumb-phone launcher with a zero-code declarative Watch Face Format v2 watchface and a Wear OS companion synced over the Wearable Data Layer.

---

## Architecture

The monorepo consists of three Gradle application modules:

| Module | Role | Application ID | SDK | Key Tech |
| :--- | :--- | :--- | :--- | :--- |
| **`:app`** | Minimalist Phone Launcher & Companion | `io.github.bigknoxy.dumbkaiju` | `minSdk 28` / `targetSdk 35` | Jetpack Compose, Material 3, DataStore, UsageStats, DND Pager Mode, Pause-Code Gate |
| **`:watchface`** | Declarative Pixel Watch 3 Watchface | `io.github.bigknoxy.dumbkaiju.watchface` | `minSdk 34` / `targetSdk 35` | Pure Watch Face Format v2 (`watchface.xml`), `android:hasCode="false"`, Ambient burn-in protection |
| **`:wear`** | Wear OS Companion & Complication | `io.github.bigknoxy.dumbkaiju` | `minSdk 34` / `targetSdk 35` | Wear Compose, `DumbKaijuComplicationService`, Wearable Data Layer sync & remote Pager toggle |

---

## 3 Kaiju Themes

DumbKaiju ships with three synchronized retro themes across `:app`, `:watchface`, and `:wear`:

| Theme | Header Badge | Palette | Visual Style |
| :--- | :--- | :--- | :--- |
| **Showa CRT** *(Default)* | `[MONARCH-TERM v1.0]` | `#000000` bg · `#33FF33` primary · `#FFB000` amber accent | Phosphor terminal with toggleable CRT scanlines |
| **Heisei Shin** | `THREAT LEVEL // NOMINAL` | `#0A0A0A` bg · `#FFFFFF` primary · `#E60012` warning red | High-contrast tactical HUD with 1px industrial grid |
| **8-bit Pixel** | `[DMG-01 // KAIJU-OS]` | `#9BBC0F` · `#8BAC0F` · `#306230` · `#0F380F` | Classic DMG dot-matrix LCD with crisp 2px borders |

---

## Quick Install

### Option A: Pre-Built APKs (GitHub Releases)

1. Download the latest APKs from **[GitHub Releases](https://github.com/bigknoxy/dumbkaiju/releases/latest)**:
   - Phone: `app-debug.apk` (or release APK)
   - Pixel Watch 3: `watchface-debug.apk` and `wear-debug.apk`
2. Sideload `:app` on your phone and `:watchface` + `:wear` on your watch (see Wireless Debugging below).
3. On the watch, long-press the watch face &rarr; **Add** &rarr; select **DumbKaiju** and assign the **DumbKaiju** complication to Slot 1.

### Option B: Wireless Debugging (`adb`)

Keep your Android phone, Pixel Watch 3, and computer on the same Wi-Fi network.

1. **Enable Wireless Debugging** on both devices:
   - Enable **Developer options** (tap **Build number** 7 times in **Settings &rarr; About phone/watch**).
   - Open **Settings &rarr; Developer options &rarr; Wireless debugging** and switch it **On**.
2. **Pair each device (one-time)** using **Pair device with pairing code** (`<IP:PAIR_PORT>` + 6-digit code):

```bash
adb pair <PHONE_IP:PAIR_PORT>
adb pair <WATCH_IP:PAIR_PORT>
```

3. **Connect & install APKs** using the main Wireless debugging `<IP:PORT>` (different from the pairing port):

```bash
adb connect <PHONE_IP:PORT>
adb connect <WATCH_IP:PORT>

adb -s <PHONE_IP:PORT> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <WATCH_IP:PORT> install -r watchface/build/outputs/apk/debug/watchface-debug.apk
adb -s <WATCH_IP:PORT> install -r wear/build/outputs/apk/debug/wear-debug.apk
```

---

## Required One-Time Phone Permissions

After installing `:app` on your phone, grant these three permissions once in Android Settings (or via the launcher's Settings screen):

- **Usage Access** (`Settings -> Apps -> Special app access -> Usage access -> DumbKaiju`) — tracks daily screen-time and app launches for Insights and synced watch complications.
  > **Android 13/14/15 Sideload Note:** If the Usage Access toggle is grayed out (*"Restricted setting"*), tap **`[1. OPEN APP INFO (RESTRICTED SETTINGS)]`** in Insights (or open **Settings → Apps → DumbKaiju**), tap the **⋮** menu (top-right) → **Allow restricted settings**, then enable Usage Access.
- **Do Not Disturb Access** (`Settings -> Apps -> Special app access -> Do Not Disturb access -> DumbKaiju`) — lets Pager Mode switch interruption filters automatically from your phone or watch.
- **Default Home App** (`Settings -> Apps -> Default apps -> Home app -> DumbKaiju`) — activates DumbKaiju as your minimalist phone launcher.

---

## Wearable Data Layer Contract

`:app` and `:wear` share `applicationId = "io.github.bigknoxy.dumbkaiju"` and exchange state over Play Services Wearable APIs:

| Path | Mechanism | Direction | Details |
| :--- | :--- | :--- | :--- |
| `/dumbkaiju/state` | `DataClient` (`PutDataMapRequest`, urgent) | `:app` &rarr; `:wear` | Syncs `pagerModeActive` (Boolean), `activeTheme` (`SHOWA_CRT` \| `HEISEI_SHIN` \| `PIXEL_8BIT`), `dailyScreenTimeMinutes` (Int), and `timestamp` (Long); triggers complication refresh via `DumbKaijuWearableListenerService`. |
| `/dumbkaiju/toggle_pager` | `MessageClient` | `:wear` &rarr; `:app` | Handled by `WearCommandListenerService` on `:app`; toggles Pager Mode, applies DND filter, and re-syncs `/dumbkaiju/state`. |

---

## Headless Linux Build & Deploy

Bootstrap OpenJDK 21, `libxml2-utils` (`xmllint`), and Android SDK (`platform-tools`, `build-tools;35.0.0`, `platforms;android-35`, `platforms;android-34`):

```bash
./scripts/setup-headless-env.sh
```

Validate `watchface/src/main/res/raw/watchface.xml` with `xmllint` and build all three debug APKs:

```bash
./scripts/build-and-push.sh
```

Build and deploy over Wireless Debugging ADB in one command:

```bash
./scripts/build-and-push.sh --phone <PHONE_IP:PORT> --watch <WATCH_IP:PORT>
# Or via environment variables:
PHONE_ADDR=<PHONE_IP:PORT> WATCH_ADDR=<WATCH_IP:PORT> ./scripts/build-and-push.sh
```

---

## Versioning & Automated Releases

Module versions are defined in `app/build.gradle.kts`, `watchface/build.gradle.kts`, and `wear/build.gradle.kts` (`versionCode` / `versionName`). To cut a new tagged release and publish APKs to GitHub Releases:

```bash
git tag v1.0.0 && git push --tags
```
