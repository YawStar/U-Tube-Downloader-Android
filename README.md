<div align="center">
<img src=".github/images/app_icon.png" width="80" height="80" alt="yt-dlp GUI">

# YawStar U-Tube Downloader (Android)

A modern, open-source Android video and audio downloader powered by **yt-dlp** (`youtubedl-android`), **FFmpeg**, and **QuickJS**, built with a clean, SnapTube-inspired Material You interface. If you want to download the `Desktop` version, you can get it [here](https://github.com/YawStar/U-Tube-Downloader/)

Download videos, music, and playlists from YouTube, Facebook, Instagram, TikTok, X (Twitter), Vimeo, Dailymotion, Twitch, and thousands of other supported websites.


![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)
[![Release](https://img.shields.io/github/v/release/YawStar/U-Tube-Downloader?color=f0f0f0&labelColor=555555)](https://github.com/YawStar/U-Tube-Downloader-Android/releases)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/license-GPL--3.0-blue)
![Status](https://img.shields.io/badge/status-active-success)
[![Telegram](https://img.shields.io/badge/Telegram-YawStar-26A5E4?style=flat-square&logo=telegram&logoColor=white)](https://t.me/yawstarofficial)

</div>


## Screenshots

| Home & Quick Access | Format & Download Options | Downloading |
| :---: | :---: | :---: |
| <img src=".github/images/screenshots/Main.jpg" width="250" alt="Home Screen"/> | <img src=".github/images/screenshots/Download_Options.jpg" width="250" alt="Parsing Link"/> | <img src=".github/images/screenshots/Downloading.jpg" width="250" alt="Download Options"/> |


---

## Key Features

### Smart Link Handling
* **1,000+ Supported Sites:** Quick-access shortcuts for YouTube, Facebook, X, Instagram, TikTok, Vimeo, Dailymotion, and Twitch, plus support for any `yt-dlp` compatible URL.
* **Smart Clipboard Detection:** Automatically detects copied links on the Home screen and expands the paste button to fetch formats immediately.
* **In-App Browser with Smart Detection:** Browse sites directly inside the app; the floating download button automatically appears only on pages containing downloadable media (videos, Reels, Shorts, posts).
* **Dedicated Website Sign-In (`WebLoginActivity`):** Log in directly to YouTube, Facebook, Instagram, TikTok, X, or any site to access private or age-restricted content. Cookies are stored securely per domain in a unified `cookies.txt` without overwriting existing logins, with automatic browser-type switching (Phone / Chrome / Desktop) for compatibility.

### Flexible Formats & Per-Download Customization
* **Real Format Fetching:** Reads exact available video resolutions and audio bitrates directly from `yt-dlp` before downloading.
* **Playlist Support:** Open playlist links (`youtube.com/playlist?list=...`) to view thumbnails, titles, and durations, batch-select up to 300 videos, and download them all as Video (360p–1080p / Best) or Music (M4A / MP3 128K–320K).
* **Custom Rename Before Download:** Tap the pencil icon on the download card to set a custom filename (with automatic extension handling) overriding the default template.
* **Per-Download Adjustment Chips:** Fine-tune individual downloads on the fly without changing global settings:
  * **Cut / Trim:** Select start and end timestamps (via slider or manual input) to download only a specific section (`--download-sections`), with optional exact keyframe cutting.
  * **Split by Chapters:** Automatically split a video into separate files per chapter (`--split-chapters`) alongside the full video.
  * **SponsorBlock:** Remove sponsor segments, intros, outros, or interactions using customizable SponsorBlock categories and API URL.
  * **Subtitles & Thumbnails:** Toggle embedded subtitles, external subtitle files (auto-generated or manual), thumbnail embedding, and thumbnail saving per download.
  * **Embed Metadata & Convert to AVC:** Toggle metadata embedding or H.264 conversion for a single download.

### Gallery-Ready Codecs & Built-in FFmpeg Processing
* **Auto H.264 (AVC) Compatibility:** Automatically checks device hardware decoders and re-encodes incompatible AV1 / VP9 / HEVC streams to H.264 (AVC) so videos play smoothly in the default Android Gallery.
* **Post-Download Conversion:** Convert any saved video in your Downloaded list directly to **Audio (MP3/M4A)** or **H.264 (AVC)** using the bundled FFmpeg engine.

### Download Manager & Media Library
* **Background Service & Live Progress:** Shows video thumbnail, title, quality, percentage, download speed, and a quick cancel button in both the app and system notifications.
* **Queue & Network Controls:** Configure concurrent downloads (1–10), concurrent fragments, rate limits, download delays, scheduled download windows, metered-network restrictions, Force IPv4, and HTTP/SOCKS proxies.
* **Organized Storage (`Download/YS-UTD`):** Automatically sorts files into `Download/YS-UTD/Video`, `Download/YS-UTD/Audio`, and `Download/YS-UTD/Image`, with support for custom folders, subdirectory sorting (by Website or Media Type), and editable `yt-dlp` filename templates.
* **Persistent Download History & File Actions:** Keeps records of all downloads (including missing files with a *Download again* option), supports multi-select deletion, search, All/Video/Music filters, and displays exact `yt-dlp` commands, file paths, and source links.

### Customization, Backup & Diagnostics
* **Material You & Themes:** Supports Light, Dark, High Contrast (pure black/white), and multiple accent colors (Material You, Blue, Red, Green, Purple, Yellow, Orange, Monochrome).
* **First-Launch Setup Wizard:** Guided onboarding for permissions (Notifications, Storage/Media access, and Unrestricted Battery / Autostart shortcuts for Xiaomi/Redmi/POCO devices).
* **Backup & Restore:** Export and restore settings, search history, download history, cookies, and downloaded file lists as `.json` backups (with automatic version-upgrade backups).
* **Engine Auto-Update & Diagnostics:** Update the `yt-dlp` engine directly within the app (Stable, Nightly, Master, or custom forks), inspect JavaScript runtime (`QuickJS`) status, manage temporary/yt-dlp cache sizes, and copy crash or execution logs from the **Log** tab.

---

## Tech Stack & Versioning

* **Language & UI:** Kotlin, Jetpack Compose & Material 3 (Material You), Android WebView
* **Download Engine:** [youtubedl-android](https://github.com/yausername/youtubedl-android) (`yt-dlp` + bundled `QuickJS` runtime)
* **Media Processing:** FFmpeg (bundled native libraries for muxing, audio extraction, and H.264 re-encoding)
* **Versioning:** Managed centrally via `version.properties` (`VERSION_NAME=MAJOR.MINOR.PATCH`, with `versionCode` calculated automatically).

---

## Project Structure (Key Paths)

```text
├── .github/
│   └── image/
│       └── screenshot/        # App screenshots used in README
├── app/                       # Main Android application module
└── version.properties         # Single source of truth for app version & build number
```

---

## 🤝 Contributing

* **Source Code & Issues:** Feel free to open an issue or pull request on GitHub for bug reports and feature suggestions.

---

## 💖 Support the Developer

If you find this app useful, consider supporting its development:

- ⭐ Star this repository
- 🐛 Report bugs or suggest features via [Issues](../../issues)
- ❤️ [Donate](https://yawstardancebox.github.io/donate/)
- 🌍 Help with translations

---

## 🙏 Credits

- [yt-dlp](https://github.com/yt-dlp/yt-dlp)
- [FFmpeg](https://ffmpeg.org/)
- [Quick.js!](https://quick.js.org/)

---

## 📄 License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

---

## ⚠️ Disclaimer

This tool is intended for **personal use only**. Please respect copyright laws and the terms of service of the websites you download from. The developer is not responsible for any misuse.

---

<div align="center">

**[⬆ Back to Top](#)**

Made with 💚 by YawHackka

</div>
</dev>