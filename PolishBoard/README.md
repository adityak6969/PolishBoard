# PolishBoard AI — Offline AI Android Keyboard

A privacy-focused, offline Android keyboard (Kotlin + `llama.cpp` JNI) with Gboard-style typing and on-device **AI Polish Writing** (Basic, Natural, Professional) built for **realme 11 Pro (8 GB RAM, Android 13)** on **Windows 11**.

## 1. Prerequisites on Windows 11
1. Install **Android Studio** (Ladybug or newer) with:
   - Android SDK Platform 35 (and 33/34)
   - **NDK (Side by side)** (26.x or 27.x) and **CMake** (3.22.1+) via *SDK Manager -> SDK Tools*.
2. Install **Git for Windows**.

## 2. Fetch `llama.cpp` (One-Time Setup)
Open PowerShell in the extracted `PolishBoard` folder and run:
```powershell
.\setup_llama.ps1
```
This clones `https://github.com/ggml-org/llama.cpp` into `app/src/main/cpp/llama.cpp`.

## 3. Build Debug & Release APKs
1. Open `PolishBoard` in Android Studio and wait for Gradle Sync.
2. **Debug APK**: Click **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
   - Output: `app/build/outputs/apk/debug/app-debug.apk`
3. **Release APK**:
   - Click **Build -> Generate Signed Bundle / APK -> APK**.
   - Create or select a `.jks` keystore, choose `release`, and finish.
   - Output: `app/build/outputs/apk/release/app-release.apk`

## 4. Install & Enable on realme 11 Pro (Android 13 / ColorOS 13)
1. Transfer `app-debug.apk` (or `app-release.apk`) to your phone and tap to install (allow *Install from unknown sources* if prompted), or via USB Debugging:
   ```powershell
   adb install -r app\build\outputs\apk\release\app-release.apk
   ```
2. Open **PolishBoard AI** app:
   - Tap **1. Enable PolishBoard in System Settings** and toggle **PolishBoard AI Keyboard** ON.
   - Tap **2. Switch Active Keyboard to PolishBoard** and choose **PolishBoard AI Keyboard**.
   - Select **Qwen 2.5 1.5B Instruct (Q4_K_M)** (~1.12 GB, recommended for 8 GB RAM) or **Gemma 2 2B Instruct (Q4_K_M)** (~1.71 GB) and tap **Download Selected Offline Model** (one-time download over Wi-Fi).
3. Test in the built-in test box, then switch to WhatsApp, Gmail, LinkedIn, or Chrome. Tap **✨ AI Polish** in the top strip to review 3 suggestions across **Basic**, **Natural**, and **Professional** styles before replacing your text.

## 5. Offline Voice Typing Note
Offline voice typing uses Android's `SpeechRecognizer` with `EXTRA_PREFER_OFFLINE = true`. On ColorOS 13 / realme 11 Pro, ensure the **Offline Speech Recognition** English (US) language pack is downloaded in *System Settings -> Additional Settings -> Keyboard & Input Method -> Google Voice Typing / Speech Services by Google*.
