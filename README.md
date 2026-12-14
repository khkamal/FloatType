# FloatType – Smart Auto Typer

FloatType is a 100% local, offline native Android utility built with Kotlin, Jetpack Compose, Material 3, Android `AccessibilityService`, and `WindowManager`. It lets you paste keyword lists (including Bengali, English, Unicode, and emoji) and automatically type them sequentially into text input fields of other Android apps such as YouTube, Chrome, or Notes—without root, ADB, or external servers.

## Features Implemented
- **Multiline Keyword Editor**: Paste from clipboard, edit manually, clear, load sample Bengali/English keywords, live detected keyword counter, and preview strip.
- **Core Accessibility Typing Engine (`AutoTypingAccessibilityService` + `TypingEngine`)**:
  - Detects the currently focused editable field across application windows and verifies `isEnabled`, `isVisibleToUser`, and editability.
  - Handles placeholder hint text (`isShowingHintText`) accurately so hints are never prepended.
  - Supports **Word by Word**, **Character by Character** (Unicode grapheme-safe via `BreakIterator` so Bengali conjuncts/vowel signs and emojis never split), **Line by Line**, and **Entire Text**.
  - Supports `ACTION_SET_TEXT` + cursor positioning (`ACTION_SET_SELECTION`) with `ACTION_PASTE` fallback for custom WebViews.
  - Automatically pauses and preserves exact progress if focus is lost, the target app closes, or the screen locks.
  - Never submits forms (`ACTION_IME_ENTER`) unless explicitly enabled by the user.
- **Floating Overlay (`FloatingOverlayService`)**:
  - `WindowManager` (`TYPE_APPLICATION_OVERLAY`) draggable bubble and expandable compact control panel (`FLAG_NOT_FOCUSABLE` so target apps never lose keyboard focus).
  - Live **RUN / PAUSE / RESUME / STOP** controls, current keyword preview, progress bar, remaining count, and error/permission alerts.
  - Configurable bubble size, opacity, color, and persisted `(x, y)` position across rotations.
- **Full Typing Settings**:
  - Customizable Word Delay (`ms`/`sec`), Character Delay, Initial Start Delay, Typing Speed (CPS) with optional random variation, multi-separator parsing (`,`, `\n`, `;`, custom), After-Keyword suffix (`None`, `,`, space, newline, custom), Repeat count, Random Delay range, and Auto Scroll.
- **Presets, History & Onboarding**:
  - Local Jetpack DataStore persistence for settings, named presets (save/load/rename/delete), and recent keyword list history (load/delete/clear).
  - Dedicated Permissions & Onboarding guide with direct links to Android Overlay, Accessibility, App Info (for Android 13+ sideloaded restricted settings), and Notification settings.
  - Light/Dark/System theme and English/বাংলা UI language switcher.

## Project Structure
- `app/src/main/java/com/example/MainActivity.kt` — Main Compose host & navigation
- `app/src/main/java/com/example/floattype/FloatTypeApplication.kt` — App-level coordinator holder
- `app/src/main/java/com/example/floattype/engine/KeywordParser.kt` — Multi-separator & Unicode grapheme parser
- `app/src/main/java/com/example/floattype/engine/TypingEngine.kt` — Coroutine-based typing state machine
- `app/src/main/java/com/example/floattype/service/AutoTypingAccessibilityService.kt` — AccessibilityService text injection engine
- `app/src/main/java/com/example/floattype/service/FloatingOverlayService.kt` — Foreground `WindowManager` overlay service
- `app/src/main/java/com/example/floattype/data/` — DataStore repositories (`SettingsRepository`, `PresetRepository`, `HistoryRepository`)
- `app/src/main/java/com/example/floattype/util/PermissionManager.kt` — Real-time permission checks & system Settings intents
- `app/src/main/java/com/example/floattype/ui/` — `KeywordEditorScreen`, `SettingsScreen`, `PresetsHistoryScreen`, `OnboardingScreen`, `MainViewModel`

## Building Debug & Release APKs

### Requirements
- Android Studio Ladybug / Meerkat or newer (JDK 17+ / AGP 9.1+)
- Android SDK 36 (minimum supported runtime: Android 8.0 / API 26)

### Debug APK
In Android Studio, select **Build → Build Bundle(s) / APK(s) → Build APK(s)**, or run:
```bash
./gradlew assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Release APK
1. Generate an upload/release keystore (if you don't already have one):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Set signing environment variables and build:
   ```bash
   export KEYSTORE_PATH="./my-upload-key.jks"
   export STORE_PASSWORD="your_store_password"
   export KEY_PASSWORD="your_key_password"
   ./gradlew assembleRelease
   ```
Output APK: `app/build/outputs/apk/release/app-release.apk`

## Installing Directly on Android (Without ADB)
1. Copy `app-debug.apk` (or signed `app-release.apk`) to your Android device and tap it to install.
2. Open **FloatType** and follow the in-app **Permissions & Setup Guide**:
   - Enable **Display over other apps** for FloatType.
   - Enable **FloatType Auto Typer** under **Android Accessibility Settings** (on Android 13+, if you see *Restricted setting*, open FloatType's **App Info → ⋮ → Allow restricted settings** first).
