# News Prompter Gemini

A broadcast-grade Android teleprompter and selfie video recording app built with **Kotlin + Jetpack Compose**, **CameraX**, **WorkManager**, **Google Drive v3 REST API**, and **Firebase Cloud Messaging (FCM)**.

- **App Name:** News Prompter Gemini
- **Application ID:** `com.andrewmetry.newspromptergemini`
- **FCM Token File in Drive:** `fcm-token-gemini.txt`
- **SDK Targets:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

---

## Key Features

1. **Teleprompter (Arabic RTL & English LTR)**
   - Script picker dropdown with two labeled groups: **Assignments** and **Scripts**.
   - Smooth frame-based auto-scroll with Play/Pause.
   - Scroll speed `5–220` (default `38`) with slider and exact **±1** stepper buttons (`-1` / `+1`).
   - Font size `26–80` (default `44`) with slider and exact **±1** stepper buttons (`-1` / `+1`).
   - Paragraph navigation (**Prev Para**, **Next Para**, **Restart**) plus tap-any-paragraph to jump.
   - Gold reading guide line fixed at **38%** of the teleprompter height.
   - Per-paragraph horizontal **Mirror Mode**, fullscreen **Hide Bar / Show Controls**, and **Keep Screen Awake** toggle (screen always stays awake while playing or recording).
   - Persistent local script library (create, edit, save, delete) that works 100% offline.

2. **In-App Selfie Video Recording (CameraX)**
   - Portrait-locked filming with a ~28% height 9:16 portrait preview pane fed by the same 16:9 video stream that gets recorded.
   - Front camera by default with one-tap switch to Back camera.
   - Layout toggle remembered between sessions: **Camera: Above script** / **Camera: Below script**.
   - Clear text-labeled **START VIDEO RECORDING** / **STOP VIDEO RECORDING** button, live `REC` badge + timer, automatic permission prompt / App Settings fallback, and one-tap **Turn camera ON — film video** when camera is off.
   - **My Recordings** screen with date, duration, script title, and plain-language upload status (`Waiting to upload`, `Uploading…`, `Uploaded`).
   - Resumable background uploads powered by **WorkManager** so recordings survive app closure or network drops.

3. **Google Drive Backend (No Firestore, No Firebase Storage)**
   - Full Drive scope (`https://www.googleapis.com/auth/drive`).
   - Automatically finds or creates the Drive folder structure on sign-in.
   - Syncs JSON assignments, uploads `.mp4` videos via resumable uploads, renames finished assignment files with a `DONE_` prefix, and writes the device FCM token to `fcm-token-gemini.txt`.

---

## Google Drive Folder Layout

On first Google Sign-In, the app automatically finds or creates:

```text
My Drive/
└── News Prompter/
    ├── fcm-token-gemini.txt                  # Plain-text device FCM token (auto-updated on sign-in & refresh)
    ├── Assignments/
    │   ├── story-001.json                    # Pending assignment from assistant
    │   └── DONE_story-000.json               # Automatically prefixed with DONE_ after video upload completes
    └── Recordings/
        ├── story-001__20261208-143012.mp4    # Uploaded assignment video
        └── free__20261208-150500.mp4         # Uploaded free-script video
```

### Assignment JSON Format (`Assignments/*.json`)

```json
{
  "id": "story-20261208-01",
  "headline": "عاجل: قرارات اقتصادية جديدة اليوم",
  "script": "أهلاً بكم في تغطية إخبارية عاجلة...\n\nالفقرة الثانية هنا...",
  "created_at": "2026-12-08T14:00:00Z"
}
```

---

## FCM Push Notification Format (Data Message)

Firebase is used **exclusively for FCM push notifications**. Your assistant's script reads the device token from `News Prompter/fcm-token-gemini.txt` and sends an **FCM v1 data message**:

```json
{
  "message": {
    "token": "<TOKEN_FROM_fcm-token-gemini.txt>",
    "android": {
      "priority": "HIGH"
    },
    "data": {
      "assignment_id": "story-20261208-01",
      "headline": "عاجل: قرارات اقتصادية جديدة اليوم",
      "script": "Optional — if omitted, the app syncs the full script from Drive"
    }
  }
}
```

- When received, the app displays a high-importance (heads-up) notification showing the `headline`.
- Tapping the notification opens the app directly into the teleprompter with that assignment loaded and ready to film.

---

## Setup Steps (Firebase + Google Cloud + OAuth Consent)

Follow these steps in order before building your signed release:

### 1. Create the Firebase Project & Download `google-services.json`
1. Go to the [Firebase Console](https://console.firebase.google.com/) and create a new project (or select an existing one).
2. Click **Add app → Android**.
3. Enter the exact Android package name:
   ```text
   com.andrewmetry.newspromptergemini
   ```
4. Add your app's **SHA-1** signing certificate fingerprint (from your release keystore — and also your Play App Signing SHA-1 from Google Play Console once created).
5. Download `google-services.json`.
6. For local builds, replace `app/google-services.json` with the downloaded file. For GitHub Actions, save its raw JSON text into the `GOOGLE_SERVICES_JSON` repository secret (see below).

### 2. Enable Google Drive API & Configure OAuth Consent in Google Cloud
1. Open the [Google Cloud Console](https://console.cloud.google.com/) and select the **same project** created by Firebase.
2. Navigate to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.
3. Navigate to **APIs & Services → OAuth consent screen**:
   - Choose **External** (or Internal if using Google Workspace).
   - Fill in App Name (`News Prompter Gemini`), support email, and developer contact email.
   - Under **Scopes**, add `https://www.googleapis.com/auth/drive`.
   - Under **Test users**, add your Google email address (and your assistant's if testing).
4. Navigate to **APIs & Services → Credentials**:
   - Ensure an **Android OAuth 2.0 Client ID** exists for package `com.andrewmetry.newspromptergemini` with your release keystore SHA-1 (and Play App Signing SHA-1 after uploading to Play Console).

---

## Generating a Release Keystore

If you do not already have an Android upload keystore:

```bash
keytool -genkeypair -v   -keystore release-keystore.jks   -keyalg RSA -keysize 2048 -validity 10000   -alias newsprompter
```

Encode it to Base64 for GitHub Actions:

```bash
base64 -w 0 release-keystore.jks > keystore.b64.txt
```
*(On macOS, use `base64 -i release-keystore.jks | tr -d '\n' > keystore.b64.txt`.)*

---

## GitHub Actions Secrets

In your GitHub repository, go to **Settings → Secrets and variables → Actions** and add these 5 repository secrets:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded contents of your `release-keystore.jks` file (single line). |
| `KEY_ALIAS` | The alias used when generating the keystore (e.g., `newsprompter`). |
| `KEYSTORE_PASSWORD` | Password for the keystore file. |
| `KEY_PASSWORD` | Password for the private key inside the keystore. |
| `GOOGLE_SERVICES_JSON` | Full raw JSON content of your real `google-services.json` downloaded from Firebase. |

### Building via GitHub Actions
- Push to `main` (or trigger **Build Signed Release AAB** manually from the **Actions** tab).
- The workflow explicitly installs `platform-tools`, `platforms;android-36`, and `build-tools;36.0.0`, sets `versionCode` from `GITHUB_RUN_NUMBER`, runs `gradle bundleRelease`, and uploads `app-release.aab` as a downloadable workflow artifact ready for Google Play Internal Testing.

### Building Locally
1. Replace `app/google-services.json` with your real Firebase file.
2. Open the project in Android Studio (JDK 17, Android SDK 36) or run:
   ```bash
   gradle assembleDebug
   ```
