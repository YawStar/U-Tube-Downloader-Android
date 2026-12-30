<div id="top"></div>
<div align="center">
<img src=".github/images/app_icon.png" width="80" height="80" alt="YawStar U-Tube Downloader">

# YawStar U-Tube Downloader (Android)
</div>

A modern, open-source Android video and audio downloader powered by **yt-dlp** (`youtubedl-android`), **FFmpeg**, and **QuickJS**, built with a clean, SnapTube-inspired Material You interface. Looking for the **Desktop** version? Get it [here](https://github.com/YawStar/U-Tube-Downloader).

Download videos, music, and playlists from YouTube, Facebook, Instagram, TikTok, X (Twitter), Vimeo, Dailymotion, Twitch, and thousands of other supported websites.

**YouTube နှင့် အခြားသော ဝဘ်ဆိုဒ်များစွာမှ အရည်အသွေးမြင့် ဗီဒီယိုများ၊ အသံဖိုင်များနှင့် ပလေးလစ် (Playlist) များကို Android ဖုန်းပေါ်မှ တိုက်ရိုက် ဒေါင်းလုဒ်လုပ်နိုင်ပါသည်။ Android 10 နှင့် အထက် လိုအပ်ပြီး၊ ဖုန်းအများစုအတွက် `arm64-v8a` APK ကို ရွေးချယ်ပါ။**

![Platform](https://img.shields.io/badge/platform-Android%2010%2B-3DDC84?logo=android&logoColor=white)
[![Release](https://img.shields.io/github/v/release/YawStar/U-Tube-Downloader-Android?color=f0f0f0&labelColor=555555)](https://github.com/YawStar/U-Tube-Downloader-Android/releases)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
![Status](https://img.shields.io/badge/status-active-success)

---

<a id="table-of-contents"></a>

## 📑 Table of Contents

- [Download & Installation](#download--installation)
- [System Requirements](#system-requirements)
- [Screenshots](#screenshots)
- [How to Use](#how-to-use)
- [Key Features](#key-features)
- [Permissions & Privacy](#permissions--privacy)
- [FAQ / Troubleshooting](#faq--troubleshooting)
- [Tech Stack & Versioning](#tech-stack--versioning)
- [Build from Source](#build-from-source)
- [Project Structure](#project-structure)
- [Changelog](#changelog)
- [Contributing](#contributing)
- [Support the Developer](#support-the-developer)
- [Credits](#credits)
- [License](#license)
- [Disclaimer](#disclaimer)

---

<a id="download--installation"></a>

## ⬇️ Download & Installation

Download the latest APK from the [**Releases**](https://github.com/YawStar/U-Tube-Downloader-Android/releases) page, then choose the variant that matches your device:

| APK variant | Choose this if… |
| --- | --- |
| `arm64-v8a` | You have a modern Android phone or tablet (**recommended for most users**) |
| `armeabi-v7a` | You have an older 32-bit ARM device |
| `x86_64` | You use an x86_64 emulator or Intel-based device |
| `x86` | You use an older 32-bit x86 emulator or device |
| `universal` | You are not sure which architecture your device uses (largest download) |

> 💡 **Tip:** If you are not sure, try `arm64-v8a` first — almost all phones sold in recent years use it. The `universal` APK works on every supported device, but it is much larger because it contains the native libraries for all architectures.

### Installation steps

1. Download the APK for your device from [Releases](https://github.com/YawStar/U-Tube-Downloader-Android/releases).
2. Open the downloaded `.apk` file. If Android asks, allow your browser or file manager to **install unknown apps** for this installation.
3. Tap **Install** and open the app.
4. On first launch, follow the setup wizard to grant the permissions the app needs (notifications, storage/media access, and unrestricted battery usage). On Xiaomi / Redmi / POCO devices, also enable **Autostart** so background downloads are not stopped by the system.

To update, simply download the newer APK (same architecture) and install it over the existing app — your settings, history, and downloads are kept.

---

<a id="system-requirements"></a>

## 📱 System Requirements

- **Android:** 10 (API 29) or later — Android 9 and below are **not supported**
- **CPU architecture:** `arm64-v8a` (recommended), `armeabi-v7a`, `x86_64`, or `x86`
- **Storage:** Enough free space for the APK (about 82–202 MB depending on the variant), temporary files during FFmpeg merging/conversion, and your downloaded media. High-resolution (1080p/4K) downloads and H.264 re-encoding need considerably more free space.
- **Internet:** Required to fetch formats, download media, and update the yt-dlp engine
- **Permissions:** Notifications, storage/media access, and unrestricted battery usage are requested for reliable background downloads (see [Permissions & Privacy](#permissions--privacy))

> ℹ️ Older and 32-bit devices are supported, but format fetching, merging, and especially H.264 re-encoding will be noticeably slower than on a modern `arm64-v8a` phone.

---

<a id="screenshots"></a>

## 📸 Screenshots

| Home & Quick Access | Format & Download Options | Downloading |
| --- | --- | --- |
| ![Home & Quick Access](.github/images/screenshots/Main.jpg) | ![Format & Download Options](.github/images/screenshots/Download_Options.jpg) | ![Downloading](.github/images/screenshots/Downloading.jpg) |

---

<a id="how-to-use"></a>

## 🚀 How to Use

1. **Copy a link** from YouTube, Facebook, TikTok, or any supported site — the app detects copied links on the Home screen automatically. You can also browse inside the app with the built-in browser and tap the floating download button when it appears.
2. **Fetch formats** to see the real resolutions and audio bitrates available for that link.
3. **Pick a format** (video quality, or audio such as M4A / MP3), and optionally adjust the filename, trim range, subtitles, SponsorBlock, and other per-download options.
4. **Download** — progress, speed, and a cancel button are shown in the app and in the system notification, even while the app runs in the background.
5. **Find your files** in `Download/YS-UTD/Video`, `Download/YS-UTD/Audio`, or `Download/YS-UTD/Image` (or your custom folder), and manage them from the Downloaded list.

---

<a id="key-features"></a>

## 🌟 Key Features

### Smart Link Handling

- **1,000+ Supported Sites:** Quick-access shortcuts for YouTube, Facebook, X, Instagram, TikTok, Vimeo, Dailymotion, and Twitch, plus support for any `yt-dlp` compatible URL.
- **Smart Clipboard Detection:** Automatically detects copied links on the Home screen and expands the paste button to fetch formats immediately.
- **In-App Browser with Smart Detection:** Browse sites directly inside the app; the floating download button automatically appears only on pages containing downloadable media (videos, Reels, Shorts, posts).
- **Dedicated Website Sign-In (`WebLoginActivity`):** Log in directly to YouTube, Facebook, Instagram, TikTok, X, or any site to access private or age-restricted content. Cookies are stored per domain in a unified `cookies.txt` without overwriting existing logins, with automatic browser-type switching (Phone / Chrome / Desktop) for compatibility.

### Flexible Formats & Per-Download Customization

- **Real Format Fetching:** Reads exact available video resolutions and audio bitrates directly from `yt-dlp` before downloading.
- **Playlist Support:** Open playlist links (`youtube.com/playlist?list=...`) to view thumbnails, titles, and durations, batch-select up to 300 videos, and download them all as Video (360p–1080p / Best) or Music (M4A / MP3 128K–320K).
- **Custom Rename Before Download:** Tap the pencil icon on the download card to set a custom filename (with automatic extension handling) overriding the default template.
- **Per-Download Adjustment Chips:** Fine-tune individual downloads on the fly without changing global settings:
  - **Cut / Trim:** Select start and end timestamps (via slider or manual input) to download only a specific section (`--download-sections`), with optional exact keyframe cutting.
  - **Split by Chapters:** Automatically split a video into separate files per chapter (`--split-chapters`) alongside the full video.
  - **SponsorBlock:** Remove sponsor segments, intros, outros, or interactions using customizable SponsorBlock categories and API URL.
  - **Subtitles & Thumbnails:** Toggle embedded subtitles, external subtitle files (auto-generated or manual), thumbnail embedding, and thumbnail saving per download.
  - **Embed Metadata & Convert to AVC:** Toggle metadata embedding or H.264 conversion for a single download.

### Gallery-Ready Codecs & Built-in FFmpeg Processing

- **Auto H.264 (AVC) Compatibility:** Automatically checks device hardware decoders and re-encodes incompatible AV1 / VP9 / HEVC streams to H.264 (AVC) so videos play smoothly in the default Android Gallery.
- **Post-Download Conversion:** Convert any saved video in your Downloaded list directly to **Audio (MP3/M4A)** or **H.264 (AVC)** using the bundled FFmpeg engine.

### Download Manager & Media Library

- **Background Service & Live Progress:** Shows video thumbnail, title, quality, percentage, download speed, and a quick cancel button in both the app and system notifications.
- **Queue & Network Controls:** Configure concurrent downloads (1–10), concurrent fragments, rate limits, download delays, scheduled download windows, metered-network restrictions, Force IPv4, and HTTP/SOCKS proxies.
- **Organized Storage (`Download/YS-UTD`):** Automatically sorts files into `Download/YS-UTD/Video`, `Download/YS-UTD/Audio`, and `Download/YS-UTD/Image`, with support for custom folders, subdirectory sorting (by Website or Media Type), and editable `yt-dlp` filename templates.
- **Persistent Download History & File Actions:** Keeps records of all downloads (including missing files with a *Download again* option), supports multi-select deletion, search, All/Video/Music filters, and displays exact `yt-dlp` commands, file paths, and source links.

### Customization, Backup & Diagnostics

- **Material You & Themes:** Supports Light, Dark, High Contrast (pure black/white), and multiple accent colors (Material You, Blue, Red, Green, Purple, Yellow, Orange, Monochrome).
- **First-Launch Setup Wizard:** Guided onboarding for permissions (Notifications, Storage/Media access, and Unrestricted Battery / Autostart shortcuts for Xiaomi/Redmi/POCO devices).
- **Backup & Restore:** Export and restore settings, search history, download history, cookies, and downloaded file lists as `.json` backups (with automatic version-upgrade backups).
- **Engine Auto-Update & Diagnostics:** Update the `yt-dlp` engine directly within the app (Stable, Nightly, Master, or custom forks), inspect JavaScript runtime (`QuickJS`) status, manage temporary/yt-dlp cache sizes, and copy crash or execution logs from the **Log** tab.

---

<a id="permissions--privacy"></a>

## 🔐 Permissions & Privacy

The app only asks for permissions that its download features need:

| Permission | Why it is needed |
| --- | --- |
| Internet & network state | Fetch formats, download media, and check the connection type (e.g. metered-network restrictions) |
| Storage / media access (incl. all-files access) | Save downloads to `Download/YS-UTD` or your custom folder, and manage downloaded files |
| Notifications | Show live download progress and completion alerts |
| Foreground service & wake lock | Keep downloads running reliably in the background |
| Unrestricted battery usage | Prevent the system from killing long background downloads |
| Exact alarms & boot completed | Run scheduled download windows at the set time, including after a restart |

**Cookies & backups:**

- Website sign-in cookies are stored **on your device** in the app's `cookies.txt`, kept separate per domain. Only sign in to sites you trust, and never share your `cookies.txt` with anyone.
- ⚠️ **Backup `.json` files can contain your cookies.** Treat a backup file like a password — do not upload it publicly or send it to other people.
- When reporting a bug, remove cookies, private links, and other personal data from any log or screenshot before posting it.

---

<a id="faq--troubleshooting"></a>

## ❓ FAQ / Troubleshooting

**Which APK should I download?**
Most modern phones need `arm64-v8a`. If installation fails or you are unsure, use the `universal` APK — it works on every supported device but is larger.

**The APK will not install ("App not installed").**
Check that your device runs **Android 10 or later**, that you downloaded the correct architecture (or `universal`), and that the download completed fully. If you previously installed a build signed with a different key, uninstall the old app first, then install again.

**A download suddenly stopped working / formats fail to load.**
Websites change often. Open the app's engine settings and **update the yt-dlp engine** (Stable, or Nightly if Stable still fails), then try again.

**The video is private, age-restricted, or asks me to sign in.**
Use the in-app **Web Login** for that site so the app can use your session cookies, then fetch the link again.

**Downloads stop when I leave the app (especially Xiaomi / Redmi / POCO).**
Allow **unrestricted battery usage** and **Autostart** for the app, and do not swipe it away from Recents during long downloads. The first-launch setup wizard links to these settings.

**The downloaded video does not play in my Gallery.**
Some sites provide AV1 / VP9 / HEVC streams that older galleries cannot decode. Enable the **Convert to AVC (H.264)** option, or convert the saved file from the Downloaded list.

**Where are my downloaded files?**
By default in `Download/YS-UTD/Video`, `Download/YS-UTD/Audio`, and `Download/YS-UTD/Image`, unless you changed the download folder in Settings.

---

<a id="tech-stack--versioning"></a>

## 🛠️ Tech Stack & Versioning

- **Language & UI:** Kotlin, Jetpack Compose & Material 3 (Material You), Android WebView
- **Download Engine:** [youtubedl-android](https://github.com/yausername/youtubedl-android) (`yt-dlp` + bundled `QuickJS` runtime)
- **Media Processing:** FFmpeg (bundled native libraries for muxing, audio extraction, and H.264 re-encoding)
- **Android SDK:** `minSdk 29` (Android 10), `targetSdk 34`, `compileSdk 34`
- **APK variants:** ABI splits for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`, plus a universal APK
- **Versioning:** Managed centrally via `version.properties` (`VERSION_NAME=MAJOR.MINOR.PATCH`, with `versionCode` calculated automatically)

---

<a id="build-from-source"></a>

## 🔨 Build from Source

**Prerequisites:**

- Android Studio (latest stable recommended)
- JDK 17
- Android SDK Platform 34
- Gradle 8.7 (as configured in `gradle/wrapper/gradle-wrapper.properties`)

**Steps:**

1. Clone this repository and open it in Android Studio.
2. Let Gradle sync and download the dependencies.
3. Run the `app` configuration on an Android 10+ device/emulator, or use **Build → Build APK(s)** to produce debug APKs.
4. To change the app version, edit `VERSION_NAME` in `version.properties` — `versionCode` is calculated from it automatically.
5. For a release build, configure your own signing key in Android Studio (**Build → Generate Signed App Bundle / APK**). Release builds are minified and resource-shrunk, and produce one APK per ABI plus a universal APK.

---

<a id="project-structure"></a>

## 📁 Project Structure

```
├── .github/
│   └── images/
│       ├── app_icon.png          # App icon used in this README
│       └── screenshots/          # App screenshots used in this README
├── app/                          # Main Android application module
│   └── src/main/
│       └── AndroidManifest.xml   # Permissions and app components
├── gradle/
│   ├── libs.versions.toml        # Dependency version catalog
│   └── wrapper/                  # Gradle wrapper configuration
├── CHANGELOG.md                  # Patch-by-patch version history
├── LICENSE                       # GPL-3.0 license
├── build.gradle.kts              # Root Gradle build configuration
├── settings.gradle.kts           # Gradle project settings
└── version.properties            # Single source of truth for app version
```

---

<a id="changelog"></a>

## 📝 Changelog

See [CHANGELOG.md](CHANGELOG.md) for the full version history, and the [Releases](https://github.com/YawStar/U-Tube-Downloader-Android/releases) page for downloadable builds.

---

<a id="contributing"></a>

## 🤝 Contributing

- **Source Code & Issues:** Feel free to open an [issue](https://github.com/YawStar/U-Tube-Downloader-Android/issues) or pull request on GitHub for bug reports and feature suggestions.
- **Reporting a bug:** Please include your app version, APK variant (e.g. `arm64-v8a`), device model, Android version, the site/link type that failed, and the steps to reproduce it. Logs copied from the app's **Log** tab are very helpful — just remove cookies and private links first.
- **Translations:** Help with translations is welcome.

---

<a id="support-the-developer"></a>

## 💖 Support the Developer

If you find this app useful, consider supporting its development:

- ⭐ Star this repository
- 🐛 Report bugs or suggest features via [Issues](https://github.com/YawStar/U-Tube-Downloader-Android/issues)
- ❤️ [Donate](https://yawstardancebox.github.io/donate)
- 📣 Follow updates on Telegram: [@yawstarofficial](https://t.me/yawstarofficial)
- 🌍 Help with translations

---

<a id="credits"></a>

## 🙏 Credits

- [yt-dlp](https://github.com/yt-dlp/yt-dlp) — the download engine
- [youtubedl-android](https://github.com/yausername/youtubedl-android) — yt-dlp and FFmpeg packaging for Android
- [FFmpeg](https://ffmpeg.org/) — media muxing, extraction, and conversion
- [QuickJS](https://bellard.org/quickjs/) — JavaScript runtime used by yt-dlp
- [SponsorBlock](https://github.com/ajayyy/SponsorBlock) — sponsor segment data and API

---

<a id="license"></a>

## 📄 License

This project is licensed under the GPL-3.0 License — see the [LICENSE](LICENSE) file for details.

---

<a id="disclaimer"></a>

## ⚠️ Disclaimer

This tool is intended for **personal use only**. Please respect copyright laws and the terms of service of the websites you download from. The developer is not responsible for any misuse. This project is not affiliated with YouTube or any other supported website.

---

[⬆ Back to Top](#top)

Made with 💚 by YawHackka
