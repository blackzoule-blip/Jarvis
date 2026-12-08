# Device test checklist

Run on a real phone (Android 8+; ideally also Android 13/14). Mark each line. For failures, use the bug template at the bottom.
Have ready: Groq key, Fish Audio key, a contact named like "Test Contact", Wi-Fi + mobile data.

## 0. First run
- [ ] App opens to the dashboard, no crash; notification permission prompt appears (Android 13+).
- [ ] Time updates each second; date is correct; battery % and charging state match the system (plug/unplug charger).
- [ ] Weather shows "Set city: Tools > Weather" (no fake data).
- [ ] Layout fits without scrolling on your screen; mic and bottom nav reachable.
- [ ] Globe, waveform and mic animate smoothly.

## 1. AI chat (Groq)
- [ ] With no key: chat shows the red "API key or model missing" banner; sending gives a friendly message, no crash.
- [ ] Bad key: **Save & test** says Groq rejected the key.
- [ ] Good key: **Load models** lists models; select one; **Save & test** says connection successful.
- [ ] Ask "Explain how a battery works in 3 sentences": reply streams in; Stop button cancels mid-reply.
- [ ] Follow-up ("Now explain it to a child") uses context.
- [ ] Tamil script question gets a Tamil reply. "inniku weather epdi irukku" gets a Tanglish/Tamil reply.
- [ ] "What is today's date?" is correct. "How much battery do I have?" matches the phone.
- [ ] Airplane mode: friendly "unable to connect" message.

## 2. Voice input
- [ ] Tap mic: permission prompt; **Deny**: friendly message. Tap again after granting: "Listening...", live words appear.
- [ ] English sentence is transcribed, answered, and spoken.
- [ ] Switch to தமிழ், speak Tamil: transcript is Tamil and the reply is Tamil.
- [ ] Silence: "I didn't catch that", state returns to idle after a few seconds.
- [ ] Tap mic while listening cancels; tap while speaking stops speech; tap while thinking cancels.
- [ ] Airplane mode: friendly recognizer/network message.

## 3. Voice output (Fish Audio)
- [ ] No Fish key: voice-initiated question answers in text and says voice isn't configured.
- [ ] Voice settings: key saved; **Test English** speaks; **Test தமிழ்** speaks (note how Tamil sounds: pronunciation, numbers).
- [ ] Voice search (Any / English / Tamil) lists voices; play icon previews; selecting + Save changes the voice.
- [ ] Speed and volume sliders change the next test.
- [ ] Ask for a long answer (~10 sentences): starts quickly, plays continuously, Stop works instantly.
- [ ] Wrong key: "Fish Audio rejected my API key". Wrong voice ID: friendly voice/model message.
- [ ] Auto-play off: replies stay silent.

## 4. Phone actions
- [ ] "Open YouTube", "Open Play Store", "Open camera", "Open Settings" work; "Open NonexistentApp" says it couldn't find it.
- [ ] Apps tab lists apps with icons; search filters; tapping launches; Wi-Fi/Bluetooth/Display/Sound shortcuts open those pages.
- [ ] "Call <contact>": contacts permission prompt, confirmation dialog, dialer opens pre-filled, nothing dials until you press call.
- [ ] Two matching contacts: chooser appears. No match: friendly message. Deny contacts permission: friendly message.
- [ ] "Message <contact> saying I'll be late": confirmation, then an editable draft; nothing sends until you press send.
- [ ] Quick actions on Home (YouTube, Play Store, Call = dialer only, Messages, Settings, Camera) all open.

## 5. Tools
- [ ] Calculator: `2+3×4`=14, `(2+3)×4`=20, `10÷4`=2.5, `√(16)`=4, `1÷0` shows Error.
- [ ] Unit converter: 1 km→mi ≈ 0.621371; 100 °C→°F = 212.
- [ ] Translator: English→Tamil result is sensible; Copy and Speak work.
- [ ] Web search: Wikipedia results open the page; "Search the web" opens the browser.
- [ ] Weather: set a city, values appear with "Source: Open-Meteo"; dashboard panel shows the same temperature. "Use my location" asks permission; says so if no fix.
- [ ] Notes: create, edit, delete; survive app restart.
- [ ] Timer 1 min: counts down; leave the app; notification arrives at 0:00. Cancel works.
- [ ] Stopwatch: start, lap, stop, reset.
- [ ] Text to Speech and Speech to Text tools work; Copy works.
- [ ] QR scanner: scan a QR code; text shown; link opens only when you tap Open link.

## 6. Reminders and notifications
- [ ] Reminders screen: create, edit, mark done, delete.
- [ ] Say "remind me to call my friend in 2 minutes" (or a specific time): JARVIS states the exact time; it appears in the list; notification fires on time with screen off.
- [ ] "Remind me yesterday at 5": refuses, nothing scheduled.
- [ ] Past/ambiguous time: asks or refuses, never guesses silently.
- [ ] Reboot the phone with a future reminder: it still fires.
- [ ] Deny notifications: red banner on Reminders screen; reminder still saved.
- [ ] Exact alarm banner (Android 12+): link opens the right setting.

## 7. Memory and settings
- [ ] "Remember that I prefer short answers": dialog asks first; Save adds it; Don't save doesn't.
- [ ] "Remember my password is 123456": warning shown in the dialog.
- [ ] Later reply respects the memory. Custom instructions change the style.
- [ ] Memory screen: edit, add, delete, delete all (with confirmation).
- [ ] Force-stop and reopen: chat history is still there. Clear conversation empties it, and it stays empty after restart.
- [ ] Toggle "Use saved memory" off: replies stop using memories. "Save history" off: chat is gone after restart.
- [ ] Home Memory panel count matches. MODE panel opens Settings hub; every row opens its screen; Back returns to the previous screen.
- [ ] Language screen: switching English/தமிழ் changes the recognizer language.

## 8. Errors and robustness
- [ ] Airplane mode: chat, voice, weather and search each show a friendly message, no crash.
- [ ] Revoke microphone/contacts permission in system settings, retry: friendly message, no crash.
- [ ] Rapid taps on mic and Send: no crash or double replies.
- [ ] Rotate the phone and switch apps mid-reply: no crash (screen is portrait-locked).

## 9. Performance and battery
- [ ] Animations stay smooth on Home for 2 minutes; phone doesn't get hot.
- [ ] With the screen off or app in background, battery settings show near-zero JARVIS usage.
- [ ] Cold start under ~3 seconds on a mid-range phone.

## 10. Security checks
- [ ] `adb logcat | grep -i -E "gsk_|bearer"` while using the app prints nothing.
- [ ] Settings > Apps > JARVIS > Storage: clearing data removes keys and history.
- [ ] A release APK built without `local.properties` contains no key (search it with jadx or `strings`).
- [ ] If you use a proxy: the real provider keys exist only in the worker's secrets.

## 11. Release APK
Repeat sections 0-6 on the signed release APK.

---
## Bug report template (copy, fill, send)
```
Phone / Android version:
App version (Settings > About):
Build: debug / release
Checklist item:
Steps:
Expected:
Actual:
Screenshot or screen recording: (attach)
Logcat (redact any keys): adb logcat -d -s AndroidRuntime:E | tail -50
```
