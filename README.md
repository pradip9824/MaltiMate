# MaltiMate — Android project

A Maltese-learning Android app with **Mina**, a TalkPal/AirLearn-style conversation tutor, and **Fenku** 🐾 — a Kelb tal-Fenek (Pharaoh Hound, Malta's national dog) mascot who cheers you on through the lesson path, streaks and celebrations. It includes a Compose UI, 20 practical lesson cards, local progress tracking, Android speech-to-text input, natural Maltese neural-voice playback, scenario roleplays (café, bus, work, shopping, doctor, small talk), Beginner/Intermediate levels, an auto-speak voice loop, a **live voice call** with Mina (continuous listen → reply → speak, with tap-to-interrupt), saved chat history, **mini-games** (⚡ Lightning Round, 🃏 Memory Pairs, 🌧️ Falling Words — offline, bonus XP, best scores), **15 achievement badges** (lessons, XP, streaks, chat, calls, games, speaking), and a built-in **offline tutor** so Mina answers usefully with no server at all. An optional backend enables full AI chat.

## Important capabilities and limits

- **Offline Mina:** works with no server and no API key. She handles greetings, café/bus/work/shopping/doctor phrases, numbers, "how do you say…?" for common words, and gentle spelling corrections.
- **Full AI chat:** requires the included backend deployed with an AI API key (free Gemini key works). The Android app never contains an API key.
- **Voice input:** uses Android's installed speech-recognition service. Maltese availability depends on the device/provider; if unavailable, choose English in the system recognizer or use the keyboard.
- **Voice output:** with the backend connected, Mina speaks with a natural Maltese neural voice (Grace, or Joseph in settings) served by the backend's `/tts` endpoint. Offline or on failure she falls back to Android TextToSpeech, whose Maltese quality depends on installed TTS engines/language packs.
- **Voice call:** tap **Call Mina** for a continuous spoken conversation. Call quality depends on the phone's speech-recognition service and how well it hears Maltese; turns are saved into chat history.
- **Progress & chat history:** stored locally on the device.
- Release APKs are signed with the project's release key (kept in GitHub Actions secrets, never in the repo). Debug APKs may not install on some phones (e.g. HyperOS) — use the signed release APK.

## Build the Android app

Push to `main` (or run **Actions → Build MaltiMate APK → Run workflow**). CI builds debug + signed release APKs and uploads them as artifacts. Signed releases are also published under **Releases** — download `MaltiMate.apk` from the latest release to install/update on a phone.

Or build locally with Android Studio (current stable), SDK Platform 35, JDK 17.

## Enable full AI chat (free: Gemini + Render)

### 1. Get a free Gemini API key
1. Go to [Google AI Studio](https://aistudio.google.com/apikey) and sign in with a Google account.
2. Click **Create API key** and copy the key. Keep it secret — never put it in the app or commit it to GitHub.

(Alternatives: a [Groq](https://console.groq.com/keys) key or an OpenAI key also work — the backend picks Gemini first, then Groq, then OpenAI, or set `AI_PROVIDER` to force one.)

### 2. Deploy the backend on Render (free)
1. Create a free account at [render.com](https://render.com) and connect your GitHub.
2. **New → Blueprint**, select this repository. Render reads `render.yaml` and creates the `maltimate-ai` web service from the `backend/` folder.
3. When prompted for environment variables, paste your key into `GEMINI_API_KEY` (leave the others blank).
4. Deploy. When it's live, open `https://YOUR-SERVICE.onrender.com/health` — it should return `{"ok":true,...,"provider":"gemini"}`.

Note: Render's free tier sleeps after ~15 idle minutes, which used to make Mina's first reply after a break take ~30–60 seconds while the server woke up. This repo's `.github/workflows/keep-alive.yml` pings `/health` every 10 minutes to keep the service awake and remove that break. Be aware this uses nearly all of Render's 750 free instance-hours per month for this one service (24×31 = 744 hours), so don't add a second always-on free service on the same account. GitHub's scheduled workflows can occasionally be delayed, so a rare wake-up pause is still possible; the app waits, retries, and falls back to offline Mina if the server can't be reached.

### 3. Connect the app
Mina's server is **built into the app** (`https://maltimate-ai.onrender.com`), so full AI chat, voice call, natural voices and pronunciation checking work straight after installing — no setup. If you deploy your own backend, tap the gear icon (top right) and enter your server base URL (do **not** add `/chat`) to override the built-in one; clear the field to return to the built-in server.

Backend API: `POST /chat` with JSON `{"message":"...","history":[],"mode":"Café","level":"Beginner"}` returns `{"reply":"...","speak":"..."}` where `speak` is the natural Maltese line Mina says aloud. `POST /tts` with `{"text":"Bonġu!","voice":"grace"}` returns MP3 audio in a Maltese neural voice (`joseph` also available). `GET /health` reports the active provider without exposing keys. Requests are rate-limited to 30/minute per IP. Before a public launch, add authentication and usage limits; AI API usage beyond free tiers may incur charges from the provider.

## Share with friends

Send friends this link — Mina is built in, so they just install and start learning:

**https://github.com/pradip9824/MaltiMate/releases/latest**

Download `MaltiMate.apk` from the latest release and open it to install (Android only). Because the APK comes from outside the Play Store, Android will ask to allow installs from the browser/files app ("Install unknown apps") — allow it for that app, then install. The in-app **Share MaltiMate** button (Home screen and Settings) sends this link with a friendly message.

Note: everyone who installs the app shares the same free AI quota on the built-in server (about 500 AI messages/day in total across all users, with a soft cap of 150/day per person). If the day's quota runs out, Mina answers with her offline tutor and lessons keep working; full AI returns the next day.

## Project structure

- `app/` — Android app (Kotlin + Jetpack Compose, single-file UI)
- `backend/` — small Node.js/Express AI proxy (Gemini / Groq / OpenAI); protects the provider API key from the app
- `render.yaml` — one-click Render deployment for the backend
- `.github/workflows/android.yml` — automated debug + signed release APK build
- `.github/workflows/keep-alive.yml` — pings the Render backend every 10 minutes so Mina doesn't take a wake-up break
