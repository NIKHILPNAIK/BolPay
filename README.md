<div align="center">

<img src="assets/icon.png" alt="BolPay Logo" width="112" height="112" />

# BolPay

**Privacy-first UPI Payment Voice Announcer (SoundBox) for Android**

Instant spoken alerts for incoming payments from PhonePe, Google Pay, Paytm, BHIM, Amazon Pay, and bank apps — 100% local, zero cloud servers, zero bank logins.

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024)-0066FF?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Release](https://img.shields.io/badge/Download-Latest%20APK-0EA5E9?style=for-the-badge&logo=github&logoColor=white)](https://github.com/NIKHILPNAIK/BolPay/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-16A34A?style=for-the-badge)](LICENSE)

[**Download APK**](https://github.com/NIKHILPNAIK/BolPay/releases/latest) · [Demo Video](#launch-video) · [Screenshots](#screenshots) · [Features](#why-bolpay) · [Setup](#first-time-setup-on-device)

</div>

---

## Launch Video

<p align="center">
  <a href="https://github.com/NIKHILPNAIK/BolPay/releases/latest">
    <img src="assets/bolpay-launch.gif" alt="BolPay 21s Launch Video (auto-playing loop)" width="760" />
  </a>
  <br />
  <sub>Auto-playing preview — click above or download <code>bolpay-launch.mp4</code> from the <a href="https://github.com/NIKHILPNAIK/BolPay/releases/latest">latest release</a> for full 1080p HD with sound.</sub>
</p>

---

## Screenshots

<p align="center">
  <img src="assets/screenshot-home.png" alt="BolPay Pop Light Home" width="260" />
  &nbsp;&nbsp;&nbsp;
  <img src="assets/screenshot-settings.png" alt="BolPay Pop Theme and Settings" width="260" />
  &nbsp;&nbsp;&nbsp;
  <img src="assets/screenshot-voice.png" alt="BolPay Mono Dark Compact View" width="260" />
</p>

---

## Why BolPay?

Most physical soundboxes charge monthly rentals, and many announcer apps leak notifications to remote servers or expose daily shop totals on screen. **BolPay** turns any Android phone into a fast, private, customizable payment soundbox:

- **100% Local & Private** — reads incoming payment alerts on-device using `NotificationListenerService`. No backend, no account, no bank credentials.
- **Biometric / PIN Collection Vault** — the home screen shows *only* the latest payment (`₹500 · from sender`), keeping **Today's Collection**, **Last 7 Days bar chart**, **All-Time totals**, **Per-App breakdown**, **Share Summary**, and **CSV Export** locked behind fingerprint, face unlock, device PIN, or a salted 4-digit fallback PIN. Auto-locks whenever you leave the vault or background the app.
- **Smart Cross-App Deduplication** — prevents double/triple announcements when PhonePe, Google Pay, Paytm, and Bank SMS all fire for the same payment within 15 seconds (25 seconds for SMS), while still catching distinct rapid payments on the same app.
- **6 Indian Languages & 4 Announcement Styles** — speaks naturally in **English**, **ಕನ್ನಡ**, **हिन्दी**, **தமிழ்**, **తెలుగు**, and **മലയാളം** with phonetic app names (`Phone Pay`, `Pay T M`, `Bheem`, etc.) and proper singular/plural rupee & paisa wording. Choose from **Short**, **Classic**, **Personal**, or **Business** templates with a live preview quote.
- **HD Neural Voice Picker + Temporary Loud Boost (`+9 dB`)** — automatically selects Google's clearest installed neural voice (with offline fallback), lets you preview and pick individual voices, adjust speed (`Slow / Normal / Fast`), and temporarily boost media volume to max + `LoudnessEnhancer` gain during alerts before restoring your previous volume.
- **Custom & Per-App Opening Chimes (max 2s)** — keep the built-in default chime, upload your own short clip, or assign distinct chimes for **PhonePe**, **Google Pay**, and **Paytm** (validated ≤ 2 seconds via `MediaMetadataRetriever`).
- **3 Home Screen Widgets + Quick Settings Tile** — choose from the **2×1 Pill**, **4×1 Latest**, or **4×2 Recent 3** privacy-first widgets (never exposing daily totals), plus a swipe-down **BolPay Quick Settings Tile** to Mute/Resume from any screen.
- **Quiet Hours Schedule** — auto-mute spoken alerts overnight (e.g., `10:30 PM → 7:00 AM`) while still logging every incoming payment silently.
- **Encrypted Local Backup & Restore (AES-256-GCM)** — export and restore your full payment history and preferences as a passphrase-locked `.bolpay` file when switching phones.
- **Manual In-App Update Checker** — checks GitHub Releases **only** when you explicitly tap *Check for Updates* in Settings (zero background network traffic).
- **4 Live Themes + Compact Density** — switch instantly between **Neo** (electric cobalt Neubrutalism with `2.5dp` ink borders & hard shadows), **Coral**, **Mono**, and **Pop** (golden micro-dot hero, `2dp` borders & hard shadows) in **Auto / Light / Dark** mode. Organized cleanly into 4 calm Settings tabs (**Sound / Look / Rules / Data**) with **Compact Payment List** and **Reduce Animations** (ON by default).
- **Missed-Alert Call Queue** — payments arriving during phone calls are saved immediately and queued silently, then announced automatically after your call ends (or via the Home tap-to-hear banner).
- **Auto-Clean Old History & Local Debugger** — optionally auto-delete records older than `30`, `90`, or `180` days, and inspect a collapsible local-only log of the last 20 notification decisions (*Announced*, *Queued*, *Skipped*, *Ignored*) with 1-tap copy.
- **History Search & Filters** — instant search across sender name, amount, app, or raw alert text, paired with `All`, `Today`, `Yesterday`, `7 Days`, and per-app filter chips.

---

## Supported Apps

| Category | Apps |
| :--- | :--- |
| **UPI Apps** | PhonePe, PhonePe Business, Google Pay, Google Pay Business, Paytm, Paytm Business, BHIM, Amazon Pay, BharatPe, CRED, Navi, FamPay |
| **Bank Apps** | Karnataka Bank, HDFC Bank, SBI, ICICI Bank, Axis Bank, Kotak Bank |
| **Bank SMS** | Google Messages / Android MMS *(requires both bank/UPI context and explicit incoming credit phrase)* |

Handles `Notification.MessagingStyle` updates (including PhonePe's *"sent ₹1 to you."* stacked threads), BigText, InboxStyle, and standard notifications while filtering out outgoing debits, failed transactions, collect requests, and OTPs.

---

## Architecture & Tech Stack

```text
app/src/main/java/com/bolpay/app/
├── MainActivity.kt                      # FragmentActivity host + live theme/appearance binding
├── data/
│   ├── local/                           # Room database (bolpay_db), PaymentEntity, PaymentDao
│   └── prefs/                           # DataStore Preferences (bolpay_prefs)
├── service/
│   ├── PaymentAnnouncerService.kt       # NotificationListenerService + chime/TTS + Loud Boost
│   ├── NotificationParser.kt            # Credit regex, MessagingStyle & debit/OTP filtering
│   └── BootReceiver.kt                  # Requests listener rebind after reboot
├── widget/
│   └── BolPayWidgetProvider.kt          # Home screen widget (latest payment + Mute/Resume)
├── ui/
│   ├── screens/HomeScreen.kt            # LazyColumn Home, Settings, Vault & Detail sheet
│   ├── components/                      # Bento hero, Vault, Theme/Voice/Limit/Volume cards, Motion
│   └── theme/                           # Neo, Coral, Mono & Pop palettes + typography
└── utils/
    ├── DuplicateFilter.kt               # Event-ID + cross-app normalized-amount deduplication
    ├── SpeechFormatter.kt               # 6-language phonetic phrasing & 4 templates
    ├── TtsVoiceSelector.kt              # HD neural voice selection & listing
    ├── ChimeManager.kt                  # Default chime + <=2s custom audio import/validation
    └── VaultAuth.kt                     # AndroidX BiometricPrompt + SHA-256 fallback PIN
```

- **Language:** Kotlin 2.2
- **UI:** Jetpack Compose (BOM `2024.12.01`) + Material 3
- **Persistence:** Room `2.8.5` (KSP `2.3.6`) + DataStore Preferences `1.1.1`
- **Security:** AndroidX Biometric `1.1.0` + `Fragment` `1.8.5`
- **Audio:** `TextToSpeech`, `MediaPlayer`, `LoudnessEnhancer`, `MediaMetadataRetriever`
- **Build:** AGP `9.0.1`, Gradle `9.3.0`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 37`

---

## Download & Install

### Option 1: Direct APK (Recommended)

1. Go to [**Releases**](https://github.com/NIKHILPNAIK/BolPay/releases/latest) and download the latest **`BolPay-v*.apk`**.
2. Open the downloaded file on your Android phone (allow *Install unknown apps* if prompted).
3. Follow the [First-time setup](#first-time-setup-on-device) below.

### Option 2: Build from source

1. Clone the repository:
   ```bash
   git clone https://github.com/NIKHILPNAIK/BolPay.git
   cd BolPay
   ```
2. Open the folder in **Android Studio** (or build via CLI):
   ```powershell
   ./gradlew assembleDebug
   ```
3. Install on a connected Android device with USB Debugging enabled:
   ```powershell
   ./gradlew installDebug
   ```

### First-time setup on device

1. Open **BolPay** and grant **Notification Access** when prompted.
2. Set **Battery usage** to **Unrestricted** so OEM battery savers don't freeze the listener.
3. *(Optional)* Pick your **Theme**, **Language**, **Announcement Style**, **Voice Model**, or upload a **≤ 2-second custom chime** in **Voice & Settings**.
4. *(Optional)* Long-press your home screen → **Widgets** → add **BolPay** for quick status & 1-tap Mute/Resume.

---

## Privacy

- BolPay makes **zero background network requests** and never transmits transaction history to any server. The `INTERNET` permission is used strictly when you manually tap **Check for Updates** (and by Android's optional online HD neural TTS voice).
- All payment logs stay strictly on your device in local Room storage (`bolpay_db`).
- Optional **Backup & Restore** files (`.bolpay`) are encrypted locally with **AES-256-GCM + PBKDF2** using your own passphrase.
- Collection totals are hidden from the front screen and all 3 widgets and protected behind your device's biometric lock (or local salted SHA-256 PIN).

## Automated Releases (GitHub Actions)

Pushing any version tag (e.g. `git tag v1.1.0 && git push origin v1.1.0`) triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to build and publish `BolPay-v1.1.0.apk` automatically to GitHub Releases. To sign with your own release keystore, add these repository secrets under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64` — base64-encoded `.jks` keystore file
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

---

## Author

Built by **Nikhil P Naik** — [@NIKHILPNAIK](https://github.com/NIKHILPNAIK)

Licensed under the [MIT License](LICENSE).
