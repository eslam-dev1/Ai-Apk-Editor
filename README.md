# AI APK Editor

An on-device, rootless Android application built with Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, and WorkManager for inspecting, decompiling, editing, zipaligning, and signing APK archives directly on an Android device.

---

## Key Features

1. **SAF APK Picker & Inspector (`HomeScreen`)**
   - Pick any `.apk` via Android Storage Access Framework (`ActivityResultContracts.OpenDocument`) with extension and ZIP/manifest validation.
   - Copies the archive into app-private storage (`filesDir/apk_work/input.apk`) and inspects package name, version name/code, app icon, file size, and archive entry count.

2. **On-Device Decompilation (`DecompileWorker` + `APKEditor-ng / ARSCLib`)**
   - Decodes `AndroidManifest.xml`, `resources.arsc`, and binary XML resources into `filesDir/apk_work/decoded/` inside a foreground `WorkManager` worker with progress notifications and cooperative **Cancel** support.
   - Interactive, searchable expandable file tree (`Files` tab) with inline text/XML/smali preview.

3. **Quick Edits with Snapshot Undo (`EditBottomSheet`)**
   - **Change App Name:** Updates `<application android:label>` in `AndroidManifest.xml` and `app_name` in `res/values/strings.xml`.
   - **Change Version:** Updates `android:versionName` and `android:versionCode` in `AndroidManifest.xml`.
   - **Replace App Icon:** Resizes a user-picked image via SAF across `mipmap-*` density folders and removes conflicting adaptive icon XMLs if needed.
   - **Edit `strings.xml`:** DOM-safe XML modification by key.
   - **Delete Entry:** Remove files or directories from the decoded workspace tree.
   - **Undo All Edits:** Copy-on-first-edit workspace snapshot (`filesDir/apk_work/decoded_backup/`) allows full rollback.

4. **Rebuild, Zipalign, Sign & Export (`BuildWorker` + `apksig`)**
   - Compiles decoded resources back into an unsigned APK via `ApkModuleXmlEncoder`.
   - Aligns uncompressed entries (4-byte alignment) and native `.so` libraries (4096-byte page alignment) via `ZipAlignHelper`.
   - Auto-generates an RSA-2048 `PKCS12` keystore (`filesDir/keystore.jks`) with random passwords secured in `EncryptedSharedPreferences`, and signs v1 + v2 + v3 using `com.android.tools.build:apksig`.
   - Exports via `ActivityResultContracts.CreateDocument` and provides Share / Open Folder actions.

5. **Live Operation Logs & Crash Recovery (`LogScreen` + `CrashFallbackScreen`)**
   - Shared `LogRepository` collects real-time steps from workers and use cases in memory and optional `filesDir/apk_work/logs/operations.log`, with level filters, auto-scroll, expandable stack traces, and one-tap copy-to-clipboard.
   - Light / Dark / System theme switcher, Android 12+ Splash Screen (`androidx.core:core-splashscreen`), and a top-level uncaught exception boundary showing a recoverable error screen with expandable stack traces.

---

## Project Structure

```text
app/src/main/java/com/example/
├── AiApkEditorApplication.kt         # Global logging, theme init, uncaught exception handler
├── MainActivity.kt                   # SplashScreen, edge-to-edge theming, crash fallback gate
├── data/
│   ├── model/ApkModels.kt            # ApkInfo, LogItem, LogLevel, QuickEditConfig
│   ├── repository/
│   │   ├── ApkInfoRepository.kt      # SAF copy & PackageManager archive parser
│   │   ├── ApkDecompileRepository.kt # ARSCLib XmlDecoder integration & tree scanner
│   │   ├── DecodedWorkspaceBackupManager.kt # Pre-edit backup/restore & path resolution
│   │   ├── LogRepository.kt          # Singleton in-memory + file operation logger
│   │   └── CrashHandlerRepository.kt # Uncaught exception capture & session recovery
│   ├── security/
│   │   ├── KeystoreManager.kt        # PKCS12 keystore generator + EncryptedSharedPreferences
│   │   └── ApkSigningHelper.kt       # apksig v1/v2/v3 APK signer
│   └── util/
│       ├── XmlDomHelper.kt           # Safe DOM XML parser/writer
│       └── ZipAlignHelper.kt         # 4B / 4KB ZIP entry alignment
├── domain/
│   ├── model/                        # DecompileProgress, BuildProgress, DecodedFileNode
│   └── usecase/                      # Decompile, BuildApk, ChangeAppName, ChangeVersion,
│                                     # ReplaceIcon, EditString, RemoveFile, UndoEdits
├── worker/
│   ├── NotificationHelper.kt         # Foreground & result notifications
│   ├── DecompileWorker.kt            # Background WorkManager decode worker
│   └── BuildWorker.kt                # Background WorkManager rebuild/align/sign worker
├── viewmodel/
│   ├── HomeViewModel.kt              # APK selection & validation state
│   ├── ApkEditorViewModel.kt         # Workspace, edits, workers & cancellation state
│   └── LogViewModel.kt               # Filtered logs, auto-scroll, file logging toggle
└── ui/
    ├── navigation/NavGraph.kt        # Home, Workspace, and Logs destinations
    ├── screens/                      # HomeScreen, WorkspaceScreen, LogScreen, CrashFallbackScreen
    ├── components/                   # EditBottomSheet, BuildSuccessDialog
    └── theme/                        # Color.kt, Type.kt, Theme.kt (System/Light/Dark)
```

---

## How to Build

1. **Requirements**
   - Android Studio (Ladybug or newer) / JDK 21 (JDK 17+ supported)
   - Android SDK `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`
2. **Dependencies**
   - `io.github.reandroid:ARSCLib:1.4.0` (APKEditor-ng engine via Maven Central)
   - `com.android.tools.build:apksig:8.2.0`
   - `org.bouncycastle:bcpkix-jdk18on:1.78.1`
   - `androidx.work:work-runtime-ktx`, `androidx.security:security-crypto`, `androidx.core:core-splashscreen`
3. **Build Locally After Cloning from GitHub**
   ```bash
   # Decode the repository's debug keystore (ignored by git, provided as base64)
   base64 -d debug.keystore.base64 > debug.keystore

   # Run unit tests & build Debug APK
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
4. **GitHub Actions CI/CD**
   - Included workflow: `.github/workflows/android-ci.yml`
   - Automatically decodes `debug.keystore`, runs `./gradlew :app:testDebugUnitTest`, builds `:app:assembleDebug`, and uploads `ai-apk-editor-debug-apk` as a workflow artifact on every push/PR to `main`/`master` or manual `workflow_dispatch`.
   - For signed **Release APK** builds via tags (`v*`) or `workflow_dispatch`, add these GitHub Repository Secrets:
     - `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w0 my-upload-key.jks`) containing key alias `upload`
     - `STORE_PASSWORD`: Keystore password
     - `KEY_PASSWORD`: Key password
   *(Optional: If testing the AI Assistant tab, configure your Gemini configuration / `.env` as needed.)*

---

## Legal Disclaimer

**Educational & Authorized Research Use Only.**

AI APK Editor is intended solely for educational purposes, inspecting your own Android applications, debugging resource/manifest builds, and authorized security research. Do **not** decompile, modify, bypass licensing, repackage, or redistribute third-party applications that you do not own or do not have explicit legal permission from the copyright holder to modify. Users are solely responsible for complying with all applicable laws, intellectual property rights, and platform terms of service.
