# J.A.R.V.I.S. (Android)

A personal AI assistant for Android: Groq for intelligence, Fish Audio for voice, Android speech recognition for listening, English and Tamil.

## Quick start
1. Get a debug APK (see `docs/BUILD.md`): GitHub Actions, or Android Studio.
2. Install it, open it, and allow notifications.
3. Tap **Hello Boss!** to open chat, then the gear icon: paste your **Groq key**, tap **Load models**, pick one, **Save & test**.
4. Tap the **Voice Mode** panel: paste your **Fish Audio key**, search/select a voice, **Test English** and **Test தமிழ்**.
5. Tap the mic on Home and talk.

## Keys and security
- Type keys into the app. They are stored encrypted on the device (Android Keystore). Never commit or paste keys in chats or issues.
- Keys in an APK or on a phone can be extracted by a determined person. For anything you distribute, use the proxy in `server/worker.js` and set the "Proxy base URL" fields.
- `local.properties` (git-ignored) can hold dev defaults for debug builds only. Those values are embedded in the debug APK.

## What it does
Dashboard with live battery, date, time and weather; AI chat with streaming and context; voice in/out; open apps, settings pages, dialer and SMS drafts (you press call/send); 13 tools; reminders with notifications; local memory you control.

## Limits (by design)
Official Android APIs only. No silent calls or messages, no changing settings, no background listening or "Hey Jarvis" wake word yet.

Testing: `docs/TESTING.md`. Building and releasing: `docs/BUILD.md`.
