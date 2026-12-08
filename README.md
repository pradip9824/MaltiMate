# MaltiMate — Android project

A starter Android app for learning Maltese. It includes a Compose UI, beginner lesson cards, local lesson-completion tracking, Android speech-to-text input, Android text-to-speech playback, and an optional AI tutor backend.

## Important capabilities and limits

- **AI conversation:** requires the included backend to be deployed and configured. The Android app does not contain an API key.
- **Voice input:** uses Android's installed speech-recognition service. Recognition language availability depends on the device/provider; Maltese may not be offered on every phone. If Maltese is unavailable, choose English in the system recognizer or use the keyboard.
- **Voice output:** uses Android TextToSpeech. Maltese voice availability depends on installed TTS engines and language packs. If Maltese is unavailable, install a compatible voice or use the text lesson.
- **Progress:** starter version stores lesson count locally on the device. The initial streak display is a placeholder and is not yet date-calculated.
- This is a starter project, not a signed production release. The debug APK is suitable for testing only.

## Build the Android app

1. Install Android Studio (current stable) on a computer.
2. Extract this folder and open the `MaltiMate` folder in Android Studio.
3. Allow Gradle sync and install Android SDK Platform 35 if prompted.
4. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
6. Copy it to your Android phone and install it. You may need to allow installation from that file manager.

### Build automatically with GitHub Actions

1. Create a GitHub repository and upload the contents of this folder.
2. Open **Actions** → **Build MaltiMate APK** → **Run workflow** (or push to `main`).
3. When complete, open the workflow run and download the `MaltiMate-debug-apk` artifact.

## Enable real AI chat

Deploy the `backend` folder to a Node.js host that supports Node 20+ and HTTPS.

Set these environment variables on the server:

- `OPENAI_API_KEY` — your API key (keep it secret; never put it in the Android app or GitHub source).
- `OPENAI_MODEL` — optional; defaults to `gpt-4o-mini`.
- `PORT` — optional; defaults to `3000`.

Then deploy:

```bash
cd backend
npm install
npm start
```

Check `https://YOUR-SERVER/health`. In MaltiMate, tap the gear icon and enter the base URL, for example `https://your-service.example.com` (do not add `/chat`). The app sends requests to `/chat`.

The backend expects `POST /chat` JSON:

```json
{"message":"How do I say good morning?","history":[]}
```

and returns:

```json
{"reply":"Bonġu means good morning."}
```

The backend is a minimal demo. Before public release, add authentication, request rate limits, usage limits, abuse protection, privacy disclosures, and a production hosting configuration. AI API usage may incur charges from the provider.

## Project structure

- `app/` — Android app (Kotlin + Jetpack Compose)
- `backend/` — small Node.js AI proxy; protects the provider API key from the app
- `.github/workflows/android.yml` — automated debug APK build
