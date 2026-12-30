<div id="top"></div>
<div align="center">
<img src=".github/images/app_icon.png" width="80" height="80" alt="YawStar U-Tube Downloader">

# YawStar U-Tube Downloader (Android)
</div>

**YouTube နှင့် အခြားသော ဝဘ်ဆိုဒ်များစွာမှ အရည်အသွေးမြင့် ဗီဒီယိုများ၊ အသံဖိုင်များနှင့် ပလေးလစ် (Playlist) များကို `yt-dlp` (`youtubedl-android`)၊ `FFmpeg` နှင့် `QuickJS` တို့ကို အသုံးပြု၍ Android ဖုန်းပေါ်မှ လွယ်ကူလျင်မြန်စွာ ဒေါင်းလုဒ်လုပ်နိုင်ပါသည်။ SnapTube ပုံစံ Material You interface ဖြင့် Kotlin နှင့် Jetpack Compose ကို အသုံးပြု၍ တည်ဆောက်ထားသည့် ခေတ်မီပြီး အဆင့်မြင့်သော Open Source Android အက်ပ်တစ်ခု ဖြစ်ပါသည်။ `Desktop` version လိုပါက [ဒီမှာ](https://github.com/YawStar/U-Tube-Downloader) သွားရောက် ဒေါင်းယူနိုင်ပါတယ်။**

**YouTube၊ Facebook၊ Instagram၊ TikTok၊ X (Twitter)၊ Vimeo၊ Dailymotion၊ Twitch နှင့် အခြားသော ဝဘ်ဆိုဒ်ပေါင်း ၁၀၀၀ ကျော်မှ ဗီဒီယိုနှင့် သီချင်းများကို လွယ်ကူစွာ ဒေါင်းလုဒ် လုပ်နိုင်ပါသည်။**

![Platform](https://img.shields.io/badge/platform-Android%2010%2B-3DDC84?logo=android&logoColor=white)
[![Release](https://img.shields.io/github/v/release/YawStar/U-Tube-Downloader-Android?color=f0f0f0&labelColor=555555)](https://github.com/YawStar/U-Tube-Downloader-Android/releases)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
![Status](https://img.shields.io/badge/status-active-success)

**မြန်မာ** | [English](README.en-us.md)

---

<a id="table-of-contents"></a>

## 📑 မာတိကာ (Table of Contents)

- [ဒေါင်းလုဒ်နှင့် တပ်ဆင်ခြင်း (Download & Installation)](#download--installation)
- [စနစ်လိုအပ်ချက်များ (System Requirements)](#system-requirements)
- [စခရင်ရှော့များ (Screenshots)](#screenshots)
- [အသုံးပြုနည်း (How to Use)](#how-to-use)
- [အဓိက အင်္ဂါရပ်များ (Key Features)](#key-features)
- [ခွင့်ပြုချက်များနှင့် ကိုယ်ရေးကိုယ်တာ (Permissions & Privacy)](#permissions--privacy)
- [မေးလေ့ရှိသော မေးခွန်းများ / ပြဿနာဖြေရှင်းခြင်း (FAQ / Troubleshooting)](#faq--troubleshooting)
- [အသုံးပြုထားသော နည်းပညာနှင့် Version စနစ် (Tech Stack & Versioning)](#tech-stack--versioning)
- [Source Code မှ Build လုပ်ခြင်း (Build from Source)](#build-from-source)
- [ပရောဂျက် တည်ဆောက်ပုံ (Project Structure)](#project-structure)
- [မူကွဲသမိုင်း (Changelog)](#changelog)
- [ပူးပေါင်းပါဝင်ခြင်း (Contributing)](#contributing)
- [ဆော့ဖ်ဝဲရေးသားသူကို ပံ့ပိုးရန် (Support the Developer)](#support-the-developer)
- [ကျေးဇူးတင်လွှာ (Credits)](#credits)
- [လိုင်စင် (License)](#license)
- [သတိပေးချက် (Disclaimer)](#disclaimer)

---

<a id="download--installation"></a>

## ⬇️ ဒေါင်းလုဒ်နှင့် တပ်ဆင်ခြင်း (Download & Installation)

နောက်ဆုံးထွက် APK ကို [**Releases**](https://github.com/YawStar/U-Tube-Downloader-Android/releases) စာမျက်နှာမှာ ဒေါင်းလုဒ်လုပ်နိုင်ပါတယ်။ မိမိဖုန်းနှင့် ကိုက်ညီသော APK အမျိုးအစားကို ရွေးချယ်ပါ။

| APK အမျိုးအစား | ဘယ်သူတွေ ရွေးသင့်သလဲ |
| --- | --- |
| `arm64-v8a` | ခေတ်မီ Android ဖုန်း/Tablet များ (**အသုံးပြုသူ အများစုအတွက် အကြံပြုပါသည်**) |
| `armeabi-v7a` | အဟောင်း 32-bit ARM စက်များ |
| `x86_64` | x86_64 Emulator သို့မဟုတ် Intel အခြေပြု စက်များ |
| `x86` | အဟောင်း 32-bit x86 Emulator သို့မဟုတ် စက်များ |
| `universal` | မိမိစက်၏ Architecture ကို မသေချာသူများ (ဖိုင်အရွယ်အစား အကြီးဆုံး) |

> 💡 **အကြံပြုချက်:** မသေချာပါက `arm64-v8a` ကို အရင်စမ်းကြည့်ပါ။ လွန်ခဲ့သော နှစ်အနည်းငယ်အတွင်း ထွက်ရှိခဲ့သော ဖုန်းအများစုမှာ ၎င်းကိုသာ အသုံးပြုထားပါတယ်။ `universal` APK သည် ထောက်ပံ့ထားသော စက်တိုင်းတွင် အလုပ်လုပ်သော်လည်း Architecture အားလုံးအတွက် Native Library များ ပါဝင်သောကြောင့် ဖိုင်အရွယ်အစား ပိုကြီးပါတယ်။

### တပ်ဆင်နည်း အဆင့်ဆင့်

1. [Releases](https://github.com/YawStar/U-Tube-Downloader-Android/releases) မှ မိမိစက်နှင့် ကိုက်ညီသော APK ကို ဒေါင်းလုဒ်လုပ်ပါ။
2. ဒေါင်းလုဒ်လုပ်ထားသော `.apk` ဖိုင်ကို ဖွင့်ပါ။ Android က မေးလာပါက Browser သို့မဟုတ် File Manager ကို **Install unknown apps** ခွင့်ပြုပေးပါ။
3. **Install** ကို နှိပ်၍ အက်ပ်ကို ဖွင့်ပါ။
4. ပထမဆုံးအကြိမ် ဖွင့်သောအခါ Setup Wizard အတိုင်း လိုအပ်သော ခွင့်ပြုချက်များ (Notifications၊ Storage/Media Access နှင့် Unrestricted Battery Usage) ကို ခွင့်ပြုပေးပါ။ Xiaomi / Redmi / POCO စက်များတွင် နောက်ကွယ်မှ ဒေါင်းလုဒ်များ မရပ်သွားစေရန် **Autostart** ကိုပါ ဖွင့်ပေးပါ။

Update လုပ်ရန် APK အသစ် (Architecture အတူတူ) ကို ဒေါင်းလုဒ်လုပ်၍ ရှိပြီးသား အက်ပ်အပေါ် ထပ်တပ်ဆင်လိုက်ရုံပါပဲ။ Settings၊ History နှင့် ဒေါင်းလုဒ်လုပ်ထားသော ဖိုင်များ ပျောက်မသွားပါ။

---

<a id="system-requirements"></a>

## 📱 စနစ်လိုအပ်ချက်များ (System Requirements)

- **Android:** 10 (API 29) နှင့် အထက် — Android 9 နှင့် အောက်များတွင် **အသုံးပြု၍ မရပါ**
- **CPU Architecture:** `arm64-v8a` (အကြံပြုပါသည်)၊ `armeabi-v7a`၊ `x86_64` သို့မဟုတ် `x86`
- **Storage:** APK ဖိုင် (အမျိုးအစားအလိုက် 82–202 MB ခန့်)၊ FFmpeg ဖြင့် ပေါင်းစည်း/ပြောင်းလဲစဉ် ယာယီဖိုင်များနှင့် ဒေါင်းလုဒ်လုပ်မည့် မီဒီယာဖိုင်များအတွက် လုံလောက်သော နေရာလွတ် လိုအပ်ပါသည်။ အရည်အသွေးမြင့် (1080p/4K) ဒေါင်းလုဒ်များနှင့် H.264 ပြန်လည်ပြောင်းလဲခြင်းအတွက် နေရာပိုမို လိုအပ်ပါသည်။
- **Internet:** Format များ စစ်ဆေးရန်၊ မီဒီယာ ဒေါင်းလုဒ်လုပ်ရန်နှင့် yt-dlp Engine ကို Update လုပ်ရန် လိုအပ်ပါသည်
- **ခွင့်ပြုချက်များ:** နောက်ကွယ်မှ ဒေါင်းလုဒ်များ စိတ်ချစွာ အလုပ်လုပ်နိုင်ရန် Notifications၊ Storage/Media Access နှင့် Unrestricted Battery Usage တို့ကို တောင်းခံပါသည် ([ခွင့်ပြုချက်များနှင့် ကိုယ်ရေးကိုယ်တာ](#permissions--privacy) ကို ကြည့်ပါ)

> ℹ️ အဟောင်းနှင့် 32-bit စက်များတွင်လည်း အသုံးပြုနိုင်သော်လည်း Format စစ်ဆေးခြင်း၊ ဖိုင်ပေါင်းစည်းခြင်းနှင့် အထူးသဖြင့် H.264 ပြန်လည်ပြောင်းလဲခြင်းတို့သည် ခေတ်မီ `arm64-v8a` ဖုန်းများထက် သိသိသာသာ နှေးပါလိမ့်မယ်။

---

<a id="screenshots"></a>

## 📸 စခရင်ရှော့များ (Screenshots)

| Home & Quick Access | Format & Download Options | Downloading |
| --- | --- | --- |
| ![Home & Quick Access](.github/images/screenshots/Main.jpg) | ![Format & Download Options](.github/images/screenshots/Download_Options.jpg) | ![Downloading](.github/images/screenshots/Downloading.jpg) |

---

<a id="how-to-use"></a>

## 🚀 အသုံးပြုနည်း (How to Use)

1. **Link ကို Copy ကူးပါ** — YouTube၊ Facebook၊ TikTok သို့မဟုတ် ထောက်ပံ့ထားသော မည်သည့်ဆိုက်မှမဆို Link ကို Copy ကူးလိုက်ပါက Home Screen တွင် အလိုအလျောက် စစ်ဆေးတွေ့ရှိပါမည်။ အက်ပ်အတွင်းရှိ Browser ဖြင့် တိုက်ရိုက်ကြည့်ရှုပြီး Download Button ပေါ်လာသောအခါ နှိပ်၍လည်း ဒေါင်းလုဒ်လုပ်နိုင်ပါသည်။
2. **Format များ စစ်ဆေးပါ** — ထို Link အတွက် ရရှိနိုင်သော အမှန်တကယ် Resolution များနှင့် Audio Bitrate များကို ကြည့်ရှုနိုင်ပါသည်။
3. **Format ရွေးချယ်ပါ** — Video Quality သို့မဟုတ် Audio (M4A / MP3) ကို ရွေးပြီး ဖိုင်အမည်၊ ဖြတ်တောက်မည့် အပိုင်း (Trim)၊ စာတန်းထိုး (Subtitles)၊ SponsorBlock စသည့် ရွေးချယ်မှုများကို လိုအပ်သလို ပြင်ဆင်နိုင်ပါသည်။
4. **ဒေါင်းလုဒ်လုပ်ပါ** — တိုးတက်မှုရာခိုင်နှုန်း၊ အမြန်နှုန်းနှင့် ရပ်တန့်ရန် Button တို့ကို အက်ပ်အတွင်းနှင့် System Notification တွင် ပြသပေးပြီး နောက်ကွယ်တွင်လည်း ဆက်လက် အလုပ်လုပ်နေပါမည်။
5. **ဖိုင်များကို ရှာဖွေပါ** — `Download/YS-UTD/Video`၊ `Download/YS-UTD/Audio` သို့မဟုတ် `Download/YS-UTD/Image` (သို့မဟုတ် မိမိသတ်မှတ်ထားသော Folder) ထဲတွင် သိမ်းဆည်းထားပြီး Downloaded စာရင်းမှ စီမံခန့်ခွဲနိုင်ပါသည်။

---

<a id="key-features"></a>

## 🌟 အဓိက အင်္ဂါရပ်များ (Key Features)

### Smart Link Handling

- **ဝဘ်ဆိုဒ် ၁၀၀၀ ကျော် ထောက်ပံ့ထားခြင်း:** YouTube၊ Facebook၊ X၊ Instagram၊ TikTok၊ Vimeo၊ Dailymotion နှင့် Twitch တို့အတွက် Quick Access Shortcut များ ပါရှိပြီး `yt-dlp` နှင့် ကိုက်ညီသော မည်သည့် URL ကိုမဆို အသုံးပြုနိုင်ပါသည်။
- **Smart Clipboard Detection:** Copy ကူးထားသော Link များကို Home Screen တွင် အလိုအလျောက် စစ်ဆေးတွေ့ရှိပြီး Paste Button ကို ချဲ့ထွင်၍ Format များကို ချက်ချင်း စစ်ဆေးပေးပါသည်။
- **Smart Detection ပါသော In-App Browser:** အက်ပ်အတွင်း၌ပင် ဝဘ်ဆိုက်များကို ကြည့်ရှုနိုင်ပြီး ဒေါင်းလုဒ်လုပ်နိုင်သော မီဒီယာ (ဗီဒီယိုများ၊ Reels၊ Shorts၊ Posts) ပါဝင်သော စာမျက်နှာများတွင်သာ Floating Download Button အလိုအလျောက် ပေါ်လာပါမည်။
- **သီးသန့် Website Sign-In (`WebLoginActivity`):** Private သို့မဟုတ် အသက်ကန့်သတ်ထားသော အကြောင်းအရာများကို ရယူနိုင်ရန် YouTube၊ Facebook၊ Instagram၊ TikTok၊ X သို့မဟုတ် မည်သည့်ဆိုက်သို့မဆို တိုက်ရိုက် Login ဝင်နိုင်ပါသည်။ Cookies များကို ရှိပြီးသား Login များ မပျက်စေဘဲ Domain အလိုက် ခွဲခြား၍ `cookies.txt` တစ်ခုတည်းတွင် သိမ်းဆည်းထားပြီး Browser အမျိုးအစား (Phone / Chrome / Desktop) ကိုလည်း အလိုအလျောက် ပြောင်းလဲပေးပါသည်။

### Flexible Formats & Per-Download Customization

- **Real Format Fetching:** ဒေါင်းလုဒ်မလုပ်မီ `yt-dlp` မှ ရရှိနိုင်သော အမှန်တကယ် Video Resolution များနှင့် Audio Bitrate များကို တိုက်ရိုက် ဖတ်ရှုပေးပါသည်။
- **Playlist Support:** Playlist Link (`youtube.com/playlist?list=...`) များကို ဖွင့်၍ Thumbnail၊ ခေါင်းစဉ်နှင့် ကြာချိန်များကို ကြည့်ရှုနိုင်ပြီး ဗီဒီယို ၃၀၀ အထိ Batch ရွေးချယ်၍ Video (360p–1080p / Best) သို့မဟုတ် Music (M4A / MP3 128K–320K) အဖြစ် အားလုံးကို ဒေါင်းလုဒ်လုပ်နိုင်ပါသည်။
- **ဒေါင်းလုဒ်မလုပ်မီ ဖိုင်အမည် ပြောင်းလဲနိုင်ခြင်း:** Download Card ပေါ်ရှိ ခဲတံပုံစံ Icon ကို နှိပ်၍ မူရင်း Template အစား မိမိနှစ်သက်သော ဖိုင်အမည်ကို သတ်မှတ်နိုင်ပါသည် (Extension ကို အလိုအလျောက် ကိုင်တွယ်ပေးပါသည်)။
- **Per-Download Adjustment Chips:** Global Settings ကို မပြောင်းလဲဘဲ ဒေါင်းလုဒ်တစ်ခုချင်းစီကို လိုအပ်သလို ပြင်ဆင်နိုင်ပါသည်။
  - **Cut / Trim:** Slider သို့မဟုတ် ကိုယ်တိုင်ရိုက်ထည့်၍ စတင်/ပြီးဆုံး အချိန်များကို ရွေးချယ်ကာ လိုအပ်သော အပိုင်းကိုသာ ဒေါင်းလုဒ်လုပ်နိုင်ပါသည် (`--download-sections`)။ Exact Keyframe Cutting ကိုလည်း ရွေးချယ်နိုင်ပါသည်။
  - **Split by Chapters:** ဗီဒီယိုအပြည့်အစုံအပြင် အခန်း (Chapter) တစ်ခုချင်းစီကို ဖိုင်သီးသန့်စီ ခွဲထုတ်ပေးပါသည် (`--split-chapters`)။
  - **SponsorBlock:** Sponsor အပိုင်းများ၊ Intro/Outro များနှင့် Interaction များကို ပြင်ဆင်နိုင်သော SponsorBlock Category များနှင့် API URL အသုံးပြု၍ ဖယ်ရှားပေးပါသည်။
  - **Subtitles & Thumbnails:** Embedded Subtitles၊ External Subtitle ဖိုင်များ (Auto-generated သို့မဟုတ် Manual)၊ Thumbnail Embedding နှင့် Thumbnail သိမ်းဆည်းခြင်းတို့ကို ဒေါင်းလုဒ်တစ်ခုချင်းစီအတွက် ဖွင့်/ပိတ် လုပ်နိုင်ပါသည်။
  - **Embed Metadata & Convert to AVC:** ဒေါင်းလုဒ်တစ်ခုတည်းအတွက် Metadata Embedding သို့မဟုတ် H.264 ပြောင်းလဲခြင်းကို ဖွင့်/ပိတ် လုပ်နိုင်ပါသည်။

### Gallery-Ready Codecs & Built-in FFmpeg Processing

- **Auto H.264 (AVC) Compatibility:** စက်၏ Hardware Decoder များကို အလိုအလျောက် စစ်ဆေး၍ မကိုက်ညီသော AV1 / VP9 / HEVC Stream များကို H.264 (AVC) သို့ ပြန်လည်ပြောင်းလဲပေးသောကြောင့် Android Gallery မူရင်းအက်ပ်တွင် ချောမွေ့စွာ ဖွင့်ကြည့်နိုင်ပါသည်။
- **Post-Download Conversion:** Downloaded စာရင်းထဲရှိ သိမ်းဆည်းထားသော မည်သည့်ဗီဒီယိုကိုမဆို ပါဝင်ပြီးသား FFmpeg Engine အသုံးပြု၍ **Audio (MP3/M4A)** သို့မဟုတ် **H.264 (AVC)** သို့ တိုက်ရိုက် ပြောင်းလဲနိုင်ပါသည်။

### Download Manager & Media Library

- **Background Service & Live Progress:** ဗီဒီယို Thumbnail၊ ခေါင်းစဉ်၊ Quality၊ ရာခိုင်နှုန်း၊ ဒေါင်းလုဒ်အမြန်နှုန်းနှင့် အမြန်ရပ်တန့်ရန် Button တို့ကို အက်ပ်အတွင်းနှင့် System Notification နှစ်နေရာလုံးတွင် ပြသပေးပါသည်။
- **Queue & Network Controls:** တစ်ပြိုင်နက် ဒေါင်းလုဒ်အရေအတွက် (1–10)၊ Concurrent Fragments၊ Rate Limit၊ Download Delay၊ Scheduled Download Window၊ Metered Network ကန့်သတ်ချက်၊ Force IPv4 နှင့် HTTP/SOCKS Proxy တို့ကို ပြင်ဆင်နိုင်ပါသည်။
- **Organized Storage (`Download/YS-UTD`):** ဖိုင်များကို `Download/YS-UTD/Video`၊ `Download/YS-UTD/Audio` နှင့် `Download/YS-UTD/Image` တို့ထဲသို့ အလိုအလျောက် ခွဲခြားသိမ်းဆည်းပေးပြီး Custom Folder၊ Subdirectory Sorting (Website သို့မဟုတ် Media Type အလိုက်) နှင့် ပြင်ဆင်နိုင်သော `yt-dlp` Filename Template တို့ကိုလည်း ထောက်ပံ့ထားပါသည်။
- **Persistent Download History & File Actions:** ဒေါင်းလုဒ်အားလုံး၏ မှတ်တမ်းကို ထိန်းသိမ်းထားပြီး (ပျောက်ဆုံးနေသော ဖိုင်များအတွက် *Download again* ရွေးချယ်မှုပါ ပါဝင်ပါသည်) Multi-select ဖျက်ခြင်း၊ ရှာဖွေခြင်း၊ All/Video/Music Filter များ အသုံးပြုနိုင်ကာ အမှန်တကယ် `yt-dlp` Command များ၊ ဖိုင်လမ်းကြောင်းများနှင့် မူရင်း Link များကိုပါ ပြသပေးပါသည်။

### Customization, Backup & Diagnostics

- **Material You & Themes:** Light၊ Dark၊ High Contrast (အမည်း/အဖြူ သက်သက်) နှင့် Accent Color အမျိုးမျိုး (Material You၊ Blue၊ Red၊ Green၊ Purple၊ Yellow၊ Orange၊ Monochrome) ကို ထောက်ပံ့ထားပါသည်။
- **First-Launch Setup Wizard:** ခွင့်ပြုချက်များ (Notifications၊ Storage/Media Access နှင့် Xiaomi/Redmi/POCO စက်များအတွက် Unrestricted Battery / Autostart Shortcut များ) အတွက် လမ်းညွှန်ပေးသော Onboarding ပါရှိပါသည်။
- **Backup & Restore:** Settings၊ Search History၊ Download History၊ Cookies နှင့် ဒေါင်းလုဒ်လုပ်ထားသော ဖိုင်စာရင်းတို့ကို `.json` Backup အဖြစ် ထုတ်ယူ/ပြန်သွင်း နိုင်ပါသည် (Version Upgrade ပြုလုပ်သောအခါ အလိုအလျောက် Backup လုပ်ပေးပါသည်)။
- **Engine Auto-Update & Diagnostics:** `yt-dlp` Engine ကို အက်ပ်အတွင်းမှ တိုက်ရိုက် Update လုပ်နိုင်ပြီး (Stable၊ Nightly၊ Master သို့မဟုတ် Custom Fork များ) JavaScript Runtime (`QuickJS`) အခြေအနေကို စစ်ဆေးနိုင်ကာ Temporary/yt-dlp Cache အရွယ်အစားများကို စီမံနိုင်ပြီး Crash သို့မဟုတ် Execution Log များကို **Log** Tab မှ Copy ကူးယူနိုင်ပါသည်။

---

<a id="permissions--privacy"></a>

## 🔐 ခွင့်ပြုချက်များနှင့် ကိုယ်ရေးကိုယ်တာ (Permissions & Privacy)

အက်ပ်သည် ၎င်း၏ ဒေါင်းလုဒ် လုပ်ဆောင်ချက်များအတွက် လိုအပ်သော ခွင့်ပြုချက်များကိုသာ တောင်းခံပါသည်။

| ခွင့်ပြုချက် | ဘာကြောင့် လိုအပ်သလဲ |
| --- | --- |
| Internet နှင့် Network State | Format များ စစ်ဆေးရန်၊ မီဒီယာ ဒေါင်းလုဒ်လုပ်ရန်နှင့် Connection အမျိုးအစား စစ်ဆေးရန် (ဥပမာ Metered Network ကန့်သတ်ချက်) |
| Storage / Media Access (All-files Access အပါအဝင်) | ဒေါင်းလုဒ်များကို `Download/YS-UTD` သို့မဟုတ် မိမိသတ်မှတ်ထားသော Folder ထဲ သိမ်းဆည်းရန်နှင့် ဒေါင်းလုဒ်လုပ်ထားသော ဖိုင်များကို စီမံရန် |
| Notifications | ဒေါင်းလုဒ် တိုးတက်မှုနှင့် ပြီးဆုံးကြောင်း အသိပေးချက်များ ပြသရန် |
| Foreground Service နှင့် Wake Lock | နောက်ကွယ်မှ ဒေါင်းလုဒ်များ စိတ်ချစွာ ဆက်လက် အလုပ်လုပ်နိုင်ရန် |
| Unrestricted Battery Usage | ကြာရှည်သော နောက်ကွယ်မှ ဒေါင်းလုဒ်များကို System က ရပ်တန့်မပစ်စေရန် |
| Exact Alarms နှင့် Boot Completed | သတ်မှတ်ထားသော အချိန်တွင် Scheduled Download Window များ အလုပ်လုပ်စေရန် (စက်ပြန်ဖွင့်ပြီးနောက်တွင်ပါ) |

**Cookies နှင့် Backup များ:**

- Website Sign-In Cookies များကို **မိမိစက်ထဲ၌သာ** အက်ပ်၏ `cookies.txt` ထဲတွင် Domain အလိုက် ခွဲခြား သိမ်းဆည်းထားပါသည်။ ယုံကြည်ရသော ဆိုက်များသို့သာ Login ဝင်ပြီး `cookies.txt` ကို မည်သူ့ကိုမျှ မပေးပါနှင့်။
- ⚠️ **Backup `.json` ဖိုင်များထဲတွင် မိမိ၏ Cookies များ ပါဝင်နိုင်ပါသည်။** Backup ဖိုင်ကို စကားဝှက်တစ်ခုကဲ့သို့ သဘောထားပါ — အများပြည်သူမြင်နိုင်သော နေရာတွင် မတင်ပါနှင့်၊ အခြားသူများထံ မပို့ပါနှင့်။
- Bug Report တင်သောအခါ Log သို့မဟုတ် Screenshot ထဲမှ Cookies၊ Private Link များနှင့် ကိုယ်ရေးကိုယ်တာ အချက်အလက်များကို ဖယ်ရှားပြီးမှ တင်ပါ။

---

<a id="faq--troubleshooting"></a>

## ❓ မေးလေ့ရှိသော မေးခွန်းများ / ပြဿနာဖြေရှင်းခြင်း (FAQ / Troubleshooting)

**ဘယ် APK ကို ဒေါင်းလုဒ်လုပ်ရမလဲ။**
ခေတ်မီဖုန်း အများစုမှာ `arm64-v8a` လိုအပ်ပါတယ်။ တပ်ဆင်မရပါက သို့မဟုတ် မသေချာပါက `universal` APK ကို အသုံးပြုပါ — ထောက်ပံ့ထားသော စက်တိုင်းတွင် အလုပ်လုပ်သော်လည်း ဖိုင်ပိုကြီးပါတယ်။

**APK တပ်ဆင်၍ မရပါ ("App not installed")။**
မိမိစက်သည် **Android 10 နှင့် အထက်** ဖြစ်ကြောင်း၊ Architecture မှန်ကန်သော APK (သို့မဟုတ် `universal`) ကို ဒေါင်းလုဒ်လုပ်ထားကြောင်းနှင့် ဒေါင်းလုဒ် အပြည့်အစုံ ပြီးဆုံးကြောင်း စစ်ဆေးပါ။ ယခင်က Signing Key မတူသော Build ကို တပ်ဆင်ထားဖူးပါက အက်ပ်အဟောင်းကို အရင် Uninstall လုပ်ပြီးမှ ပြန်တပ်ဆင်ပါ။

**ဒေါင်းလုဒ် ရုတ်တရက် အလုပ်မလုပ်တော့ပါ / Format များ စစ်ဆေး၍ မရပါ။**
ဝဘ်ဆိုက်များသည် မကြာခဏ ပြောင်းလဲလေ့ရှိပါတယ်။ အက်ပ်၏ Engine Settings ကိုဖွင့်၍ **yt-dlp Engine ကို Update လုပ်ပါ** (Stable၊ သို့မဟုတ် Stable ဖြင့်လည်း မရသေးပါက Nightly)၊ ထို့နောက် ထပ်စမ်းကြည့်ပါ။

**ဗီဒီယိုသည် Private ဖြစ်နေသည်၊ အသက်ကန့်သတ်ထားသည် သို့မဟုတ် Sign In ဝင်ရန် တောင်းဆိုနေသည်။**
ထိုဆိုက်အတွက် အက်ပ်အတွင်းရှိ **Web Login** ကို အသုံးပြု၍ Session Cookies များ ရယူပြီးမှ Link ကို ထပ်မံ စစ်ဆေးပါ။

**အက်ပ်မှ ထွက်လိုက်သောအခါ ဒေါင်းလုဒ်များ ရပ်သွားသည် (အထူးသဖြင့် Xiaomi / Redmi / POCO)။**
အက်ပ်အတွက် **Unrestricted Battery Usage** နှင့် **Autostart** ကို ခွင့်ပြုပေးပြီး ကြာရှည်သော ဒေါင်းလုဒ်များအတွင်း Recents မှ အက်ပ်ကို ပွတ်ဆွဲ၍ မပိတ်ပါနှင့်။ First-Launch Setup Wizard တွင် ထို Settings များသို့ Shortcut များ ပါရှိပါသည်။

**ဒေါင်းလုဒ်လုပ်ထားသော ဗီဒီယိုကို Gallery တွင် ဖွင့်၍ မရပါ။**
အချို့ဆိုက်များမှ AV1 / VP9 / HEVC Stream များ ပေးသောကြောင့် Gallery အဟောင်းများတွင် Decode လုပ်၍ မရနိုင်ပါ။ **Convert to AVC (H.264)** ရွေးချယ်မှုကို ဖွင့်ထားပါ၊ သို့မဟုတ် Downloaded စာရင်းမှ သိမ်းဆည်းထားသော ဖိုင်ကို ပြောင်းလဲပါ။

**ဒေါင်းလုဒ်လုပ်ထားသော ဖိုင်များ ဘယ်မှာ ရှိသလဲ။**
မူရင်းအတိုင်းဆိုပါက `Download/YS-UTD/Video`၊ `Download/YS-UTD/Audio` နှင့် `Download/YS-UTD/Image` တို့ထဲတွင် ရှိပါသည်။ Settings တွင် Download Folder ကို ပြောင်းလဲထားပါက ထိုနေရာတွင် ရှိပါမည်။

---

<a id="tech-stack--versioning"></a>

## 🛠️ အသုံးပြုထားသော နည်းပညာနှင့် Version စနစ် (Tech Stack & Versioning)

- **Language & UI:** Kotlin၊ Jetpack Compose & Material 3 (Material You)၊ Android WebView
- **Download Engine:** [youtubedl-android](https://github.com/yausername/youtubedl-android) (`yt-dlp` + ပါဝင်ပြီးသား `QuickJS` Runtime)
- **Media Processing:** FFmpeg (Muxing၊ Audio Extraction နှင့် H.264 ပြန်လည်ပြောင်းလဲခြင်းအတွက် ပါဝင်ပြီးသား Native Library များ)
- **Android SDK:** `minSdk 29` (Android 10)၊ `targetSdk 34`၊ `compileSdk 34`
- **APK အမျိုးအစားများ:** `arm64-v8a`၊ `armeabi-v7a`၊ `x86_64` နှင့် `x86` တို့အတွက် ABI Split များနှင့် Universal APK တစ်ခု
- **Versioning:** `version.properties` ဖြင့် ဗဟိုမှ စီမံထားပါသည် (`VERSION_NAME=MAJOR.MINOR.PATCH`၊ `versionCode` ကို အလိုအလျောက် တွက်ချက်ပေးပါသည်)

---

<a id="build-from-source"></a>

## 🔨 Source Code မှ Build လုပ်ခြင်း (Build from Source)

**လိုအပ်ချက်များ (Prerequisites):**

- Android Studio (နောက်ဆုံးထွက် Stable ကို အကြံပြုပါသည်)
- JDK 17
- Android SDK Platform 34
- Gradle 8.7 (`gradle/wrapper/gradle-wrapper.properties` တွင် သတ်မှတ်ထားသည့်အတိုင်း)

**အဆင့်ဆင့်:**

1. ဤ Repository ကို Clone လုပ်၍ Android Studio တွင် ဖွင့်ပါ။
2. Gradle Sync လုပ်ပြီး Dependencies များ ဒေါင်းလုဒ်လုပ်သည်ကို စောင့်ပါ။
3. `app` Configuration ကို Android 10+ စက်/Emulator တွင် Run ပါ၊ သို့မဟုတ် **Build → Build APK(s)** ဖြင့် Debug APK များ ထုတ်ယူပါ။
4. App Version ကို ပြောင်းလဲရန် `version.properties` ထဲရှိ `VERSION_NAME` ကို ပြင်ပါ — `versionCode` ကို ၎င်းမှ အလိုအလျောက် တွက်ချက်ပေးပါမည်။
5. Release Build အတွက် Android Studio တွင် မိမိ၏ Signing Key ကို ပြင်ဆင်သတ်မှတ်ပါ (**Build → Generate Signed App Bundle / APK**)။ Release Build များကို Minify နှင့် Resource Shrink လုပ်ထားပြီး ABI တစ်ခုချင်းစီအတွက် APK တစ်ခုစီနှင့် Universal APK တစ်ခု ထုတ်ပေးပါမည်။

---

<a id="project-structure"></a>

## 📁 ပရောဂျက် တည်ဆောက်ပုံ (Project Structure)

```
├── .github/
│   └── images/
│       ├── app_icon.png          # ဤ README တွင် အသုံးပြုသော App Icon
│       └── screenshots/          # ဤ README တွင် အသုံးပြုသော စခရင်ရှော့များ
├── app/                          # ပင်မ Android Application Module
│   └── src/main/
│       └── AndroidManifest.xml   # ခွင့်ပြုချက်များနှင့် App Components များ
├── gradle/
│   ├── libs.versions.toml        # Dependency Version Catalog
│   └── wrapper/                  # Gradle Wrapper Configuration
├── CHANGELOG.md                  # Patch အလိုက် မူကွဲသမိုင်း
├── LICENSE                       # GPL-3.0 လိုင်စင်
├── README.md                     # Documentation (မြန်မာ)
├── README.en-us.md               # Documentation (English)
├── build.gradle.kts              # Root Gradle Build Configuration
├── settings.gradle.kts           # Gradle Project Settings
└── version.properties            # App Version အတွက် တစ်ခုတည်းသော အရင်းအမြစ်
```

---

<a id="changelog"></a>

## 📝 မူကွဲသမိုင်း (Changelog)

မူကွဲသမိုင်း အပြည့်အစုံကို [CHANGELOG.md](CHANGELOG.md) တွင် ကြည့်ရှုနိုင်ပြီး ဒေါင်းလုဒ်လုပ်နိုင်သော Build များကို [Releases](https://github.com/YawStar/U-Tube-Downloader-Android/releases) စာမျက်နှာတွင် ရရှိနိုင်ပါသည်။

---

<a id="contributing"></a>

## 🤝 ပူးပေါင်းပါဝင်ခြင်း (Contributing)

- **Source Code နှင့် Issues:** Bug Report နှင့် Feature အကြံပြုချက်များအတွက် GitHub တွင် [Issue](https://github.com/YawStar/U-Tube-Downloader-Android/issues) သို့မဟုတ် Pull Request ဖွင့်နိုင်ပါသည်။
- **Bug Report တင်ခြင်း:** App Version၊ APK အမျိုးအစား (ဥပမာ `arm64-v8a`)၊ စက် Model၊ Android Version၊ အလုပ်မလုပ်သော ဆိုက်/Link အမျိုးအစားနှင့် ပြန်လည်ဖြစ်ပေါ်စေရန် အဆင့်များကို ထည့်သွင်းပေးပါ။ အက်ပ်၏ **Log** Tab မှ Copy ကူးထားသော Log များသည် အလွန်အထောက်အကူ ဖြစ်ပါသည် — Cookies နှင့် Private Link များကို အရင် ဖယ်ရှားပေးပါ။
- **ဘာသာပြန်ဆိုခြင်း:** ဘာသာပြန်ဆိုမှုများတွင် ကူညီပေးခြင်းကို ကြိုဆိုပါသည်။

---

<a id="support-the-developer"></a>

## 💖 ဆော့ဖ်ဝဲရေးသားသူကို ပံ့ပိုးရန် (Support the Developer)

ဤအက်ပ်သည် အသုံးဝင်သည်ဟု ထင်ပါက ဆက်လက် ဖွံ့ဖြိုးတိုးတက်စေရန် ပံ့ပိုးပေးနိုင်ပါသည်။

- ⭐ ဤ Repository ကို Star ပေးပါ
- 🐛 [Issues](https://github.com/YawStar/U-Tube-Downloader-Android/issues) မှတဆင့် Bug များ သတင်းပို့ပါ သို့မဟုတ် Feature များ အကြံပြုပါ
- ❤️ [Donate](https://yawstardancebox.github.io/donate)
- 📣 Telegram တွင် Update များ စောင့်ကြည့်ပါ — [@yawstarofficial](https://t.me/yawstarofficial)
- 🌍 ဘာသာပြန်ဆိုမှုများတွင် ကူညီပေးပါ

---

<a id="credits"></a>

## 🙏 ကျေးဇူးတင်လွှာ (Credits)

- [yt-dlp](https://github.com/yt-dlp/yt-dlp) — Download Engine
- [youtubedl-android](https://github.com/yausername/youtubedl-android) — Android အတွက် yt-dlp နှင့် FFmpeg Packaging
- [FFmpeg](https://ffmpeg.org/) — Media Muxing၊ Extraction နှင့် Conversion
- [QuickJS](https://bellard.org/quickjs/) — yt-dlp အသုံးပြုသော JavaScript Runtime
- [SponsorBlock](https://github.com/ajayyy/SponsorBlock) — Sponsor Segment Data နှင့် API

---

<a id="license"></a>

## 📄 လိုင်စင် (License)

ဤပရောဂျက်ကို GPL-3.0 လိုင်စင်ဖြင့် ထုတ်ဝေထားပါသည် — အသေးစိတ်ကို [LICENSE](LICENSE) ဖိုင်တွင် ကြည့်ရှုပါ။

---

<a id="disclaimer"></a>

## ⚠️ သတိပေးချက် (Disclaimer)

ဤ Tool သည် **ကိုယ်ပိုင်အသုံးပြုရန်အတွက်သာ** ရည်ရွယ်ပါသည်။ မူပိုင်ခွင့် ဥပဒေများနှင့် မိမိဒေါင်းလုဒ်လုပ်သော ဝဘ်ဆိုက်များ၏ ဝန်ဆောင်မှု စည်းကမ်းချက်များကို လေးစားလိုက်နာပါ။ အလွဲသုံးစားမှုများအတွက် Developer တွင် တာဝန်မရှိပါ။ ဤပရောဂျက်သည် YouTube သို့မဟုတ် အခြားသော ထောက်ပံ့ထားသည့် မည်သည့်ဝဘ်ဆိုက်နှင့်မျှ ဆက်နွယ်မှု မရှိပါ။

---
<div align="center">

**[⬆ အပေါ်သို့ ပြန်သွားရန်](#top)**

ယောဟက္က က 💚 ဖြင့်ဖန်တီးသည်

</div>
</dev>