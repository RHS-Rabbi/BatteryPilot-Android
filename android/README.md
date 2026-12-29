# BatteryPilot – Smart Battery Health Monitor

[English](#english) · [বাংলা](#বাংলা)

A free, privacy-first, offline-first native Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room**, **DataStore**, and **WorkManager**. Supports **Android 8.0+ (API 26+)** across all screen sizes and CPU architectures (universal APK).

---

## Layout Previews

<p align="center">
  <img src="docs/screenshots/dashboard-amoled.svg" alt="BatteryPilot AMOLED Black Dashboard Layout Preview" width="260" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/screenshots/charging-light.svg" alt="BatteryPilot Smart Charging Layout Preview" width="260" />
</p>

*(Vector UI layout previews — replace with real device PNG screenshots after tagging your first release.)*

---

## English

### Download
Get the latest signed universal APK from **GitHub Releases**:
- `https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/latest`

### How to Install on Your Android Phone (Step by Step)
1. **Download the APK**: Open the [GitHub Releases](https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/latest) page on your phone's browser and tap `BatteryPilot-vX.Y.Z-universal.apk` to download it (if you downloaded a `.zip` from **Actions** instead, extract it first in your File Manager).
2. **Open the File**: Pull down the notification shade or open **Files / File Manager → Downloads**, then tap the `.apk` file.
3. **Allow Unknown Apps**: If Android shows *"For your security, your phone isn't allowed to install unknown apps from this source"*, tap **Settings**, turn on **Allow from this source** for your browser/file manager, then go back and tap **Install**.
4. **Play Protect Notice**: Because BatteryPilot is sideloaded directly from GitHub rather than the Play Store, Google Play Protect may ask you to confirm. Tap **More details → Install anyway** if you downloaded it from the official GitHub Releases page.
5. **First-Launch Setup**:
   - Open **BatteryPilot** from your home screen or app drawer.
   - Allow **Notifications** (Android 13+) if you want charging alerts, the repeating charge-limit alarm, or the live notification.
   - Enable the optional **Live Background Service** if you want reliable charging alerts and screen-on/off drain tracking.
   - Follow the on-screen **OEM Battery Optimization Guide** for your phone brand so alerts are not paused.
6. **Updating Later**: Download the newer signed APK from GitHub Releases and install it right over the existing app — your saved local data stays intact.
   *(Tip: After installing, you can turn **Allow from this source** back off for extra security.)*

### Key Features
- **Optional Event-Driven Foreground Service**: Quiet persistent notification showing live **mA, W, and temperature** with **zero wake locks** and **zero polling**. On Android 8+, charging alerts and screen-on/off tracking may be unreliable when this service is turned off.
- **Universal Device Compatibility**: `minSdk 26`, universal APK, all screen sizes. Shows **hardware cycle count only where the OS provides it (Android 14+)** and `"Not available"` for missing data. Auto-detects current unit (µA/mA) and sign polarity, with manual calibration in **Settings**.
- **Charger & Cable Comparison Test**: Record and compare adapters/cables by average power (W), peak current (mA), and temperature rise (ΔT °C).
- **Deep Sleep % & Overnight Drain Test**: Uses real kernel timers (`elapsedRealtime` vs `uptimeMillis`) to report Deep Sleep %.
- **Repeating Charge-Limit Alarm**: Configurable alarm with **Snooze 10m** and **Dismiss** actions directly on the notification.
- **Quick Settings Tile & 4 Widgets**: Instant battery %, temperature, and charging status from Quick Settings or Home Screen.
- **Optional Screen-Time View**: Uses Usage Access (`UsageStatsManager`) strictly for foreground screen time — **never** shows per-app battery consumption.
- **Themes & Lifecycle-Aware Animations**: Light, Dark, and **AMOLED Black** themes; gentle liquid wave charging animation; smooth number transitions; 200–300 ms screen transitions; chart draw-in. Automatically stops animations when screen is off or system "remove animations" is enabled, plus an in-app toggle.
- **Reports & Local Backup**: Native PDF export, CSV export, and JSON backup/restore via Android Share Sheet.

### Permissions Explanation
| Permission | Why It Is Needed | Optional? |
| --- | --- | --- |
| `POST_NOTIFICATIONS` | Charging alerts, safety warnings, repeating limit alarm, and live monitoring notification (Android 13+). | Yes |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Only used if you turn on the optional background monitoring service. | Yes |
| `PACKAGE_USAGE_STATS` | Used strictly for the optional foreground Screen-Time view (never per-app battery usage). | Yes |
| `RECEIVE_BOOT_COMPLETED` | Reschedules daily cleanup, refreshes widgets, and restarts the service only if enabled. | Automatic |
| `VIBRATE` | Optional vibration on repeating charge-limit alarm. | Automatic |
| `INTERNET` | **Not requested.** 100% offline, zero ads, zero analytics, zero accounts. | None |

### Automated Signed Release APK (GitHub Actions + Secrets)
The workflow `.github/workflows/build-apk.yml`:
1. Runs unit tests and builds `BatteryPilot-debug-apk` on every push, PR, or manual run.
2. When you push a version tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`), it builds a **signed universal Release APK** and attaches it to **GitHub Releases**.

**Never commit your keystore or passwords.** Add these 4 secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded contents of your `.jks` keystore (`base64 -w 0 batterypilot-release.jks`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Key alias
- `KEY_PASSWORD`: Key password

### License
Released under the [MIT License](LICENSE).

---

## বাংলা

### ডাউনলোড
**GitHub Releases** থেকে সর্বশেষ সাইন করা ইউনিভার্সাল APK ডাউনলোড করুন:
- `https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/latest`

### ফোনে কীভাবে ইনস্টল করবেন (ধাপে ধাপে নিয়ম)
1. **APK ডাউনলোড করুন**: ফোনের ব্রাউজার থেকে **GitHub Releases** পেজে যান (`https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/latest`) এবং `BatteryPilot-vX.Y.Z-universal.apk` ফাইলটিতে ট্যাপ করে ডাউনলোড করুন। *(যদি **Actions** থেকে `.zip` ফাইল নামান, তাহলে আগে File Manager দিয়ে Extract/Unzip করে নিন।)*
2. **ফাইল ওপেন করুন**: নোটিফিকেশন বার অথবা **Files / File Manager → Downloads** ফোল্ডারে গিয়ে ডাউনলোড করা `.apk` ফাইলটিতে ট্যাপ করুন।
3. **Unknown Apps অনুমতি দিন**: যদি *"Install unknown apps"* বা নিরাপত্তার মেসেজ দেখায়, তাহলে **Settings**-এ ট্যাপ করে আপনার ব্রাউজার/ফাইল ম্যানেজারের জন্য **Allow from this source** চালু করুন, তারপর পেছনে ফিরে **Install** চাপুন।
4. **Play Protect মেসেজ এলে**: অ্যাপটি Play Store-এর বাইরে থেকে ইনস্টল করা হচ্ছে বলে Google Play Protect সতর্কতা দেখাতে পারে। আপনি অফিসিয়াল GitHub Releases থেকে ডাউনলোড করে থাকলে **More details → Install anyway**-এ ট্যাপ করুন।
5. **প্রথমবার ওপেন ও সেটআপ**:
   - হোম স্ক্রিন বা অ্যাপ ড্রয়ার থেকে **BatteryPilot** ওপেন করুন।
   - চার্জিং অ্যালার্ট, রিপিটিং চার্জ-লিমিট অ্যালার্ম ও লাইভ নোটিফিকেশনের জন্য **Notifications** (Android 13+) অনুমতি দিন।
   - নির্ভরযোগ্য চার্জিং অ্যালার্ট ও screen-on/off ড্রেইন ট্র্যাকিং চাইলে ঐচ্ছিক **Live Background Service** চালু করুন।
   - আপনার ফোনের ব্র্যান্ড অনুযায়ী অনবোর্ডিংয়ে দেখানো **Battery Optimization Guide** অনুসরণ করুন যাতে ব্যাকগ্রাউন্ডে অ্যালার্ট বন্ধ না হয়।
6. **পরে আপডেট করার নিয়ম**: নতুন ভার্সনের সাইন করা APK ডাউনলোড করে আগের অ্যাপের ওপরেই সরাসরি ইনস্টল করুন—আপনার পুরোনো সব ডেটা ঠিক থাকবে।
   *(টিপস: ইনস্টল শেষ হলে নিরাপত্তার জন্য চাইলে **Allow from this source** আবার বন্ধ করে দিতে পারেন।)*

### প্রধান ফিচারসমূহ
- **ঐচ্ছিক ব্যাকগ্রাউন্ড মনিটরিং সার্ভিস**: কোনো wake lock বা polling ছাড়াই শান্ত স্থায়ী নোটিফিকেশনে লাইভ **mA, W ও তাপমাত্রা** দেখায়। এটি বন্ধ থাকলে Android 8+ ফোনে চার্জিং অ্যালার্ট ও screen-on/off ড্রেইন ট্র্যাকিং নির্ভরযোগ্য নাও হতে পারে।
- **সব Android ফোনের জন্য উপযোগী**: `minSdk 26`, ইউনিভার্সাল APK, সব স্ক্রিন সাইজ। শুধুমাত্র OS সরবরাহ করলে (Android 14+) সাইকেল কাউন্ট দেখায়, অন্যথায় `"Not available"` দেখায়। কারেন্ট ইউনিট ও সাইন অটো-ডিটেক্ট করে এবং সেটিংসে ম্যানুয়াল ক্যালিব্রেশন রয়েছে।
- **চার্জার ও ক্যাবল তুলনা টেস্ট**: গড় পাওয়ার (W), সর্বোচ্চ কারেন্ট (mA) ও তাপমাত্রা বৃদ্ধি (ΔT) দেখে চার্জার ও ক্যাবল তুলনা করুন।
- **Deep Sleep % ও ওভারনাইট ড্রেইন টেস্ট**: কার্নেল টাইমার ব্যবহার করে প্রকৃত Deep Sleep শতাংশ হিসাব করে।
- **রিপিটিং চার্জ-লিমিট অ্যালার্ম**: নির্ধারিত সীমায় পৌঁছালে ৫ মিনিট পরপর অ্যালার্ম, নোটিফিকেশন থেকেই **Snooze 10m** ও **Dismiss** করা যায়।
- **Quick Settings Tile ও ৪টি উইজেট**: দ্রুত ব্যাটারি লেভেল, তাপমাত্রা ও চার্জিং অবস্থা দেখুন।
- **ঐচ্ছিক Screen-Time ভিউ**: Usage Access ব্যবহার করে শুধু অ্যাপের ফোরগ্রাউন্ড স্ক্রিন-টাইম দেখায়—per-app ব্যাটারি খরচ দেখায় না।
- **AMOLED Black থিম ও স্মার্ট অ্যানিমেশন**: Light, Dark ও AMOLED Black থিম; চার্জিংয়ের সময় হালকা লিকুইড ওয়েভ অ্যানিমেশন; স্ক্রিন অফ বা সিস্টেম "remove animations" চালু থাকলে অ্যানিমেশন নিজে থেকেই বন্ধ হয়।
- **PDF/CSV রিপোর্ট ও লোকাল ব্যাকআপ**: সব ডেটা সম্পূর্ণ অফলাইনে থাকে এবং Share Sheet দিয়ে শেয়ার করা যায়।

### অনুমতি (Permissions) ব্যাখ্যা
- `POST_NOTIFICATIONS`: চার্জিং অ্যালার্ট, তাপমাত্রা সতর্কতা, রিপিটিং অ্যালার্ম ও লাইভ নোটিফিকেশন (ঐচ্ছিক)।
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: শুধু আপনি ব্যাকগ্রাউন্ড মনিটরিং চালু করলে ব্যবহৃত হয় (ঐচ্ছিক)।
- `PACKAGE_USAGE_STATS`: শুধু ঐচ্ছিক Screen-Time ভিউয়ের জন্য (per-app ব্যাটারি ব্যবহার দেখায় না)।
- `RECEIVE_BOOT_COMPLETED`: রিবুটের পর উইজেট আপডেট ও চালু থাকলে সার্ভিস রিস্টার্ট করে।
- `VIBRATE`: রিপিটিং চার্জ-লিমিট অ্যালার্মের ভাইব্রেশনের জন্য।
- `INTERNET`: **কোনো ইন্টারনেট অনুমতি নেওয়া হয়নি।** ১০০% অফলাইন।

### লাইসেন্স
এই প্রজেক্টটি [MIT License](LICENSE)-এর অধীনে প্রকাশিত।
