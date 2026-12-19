# Zero Android 0.6.1-test — Operator layer + correction learning (test build)

**Side-by-side test build:** applicationId `dev.zero.companion.test`, label "Zero Test". Installs beside the working Zero 0.4.1 without replacing it or touching its data. The original signing key was not in the recovered materials, so this build is signed with a new personal test key.

## v0.6.1-test changes (20 Dec 2026)
- **Gemini key fix:** new-format AI Studio keys containing a dot (AQ.Ab...) are now accepted; pasted whitespace is trimmed. Legacy AIza keys still work.

## v0.6.0-test changes (20 Dec 2026)
- **Operator layer (pillar 2):** optional AccessibilityService ("Zero Operator") — open apps by name, tap visible labels, type drafts, scroll, home/back, screen snapshot. Enable in Tasks → Operator. Bounded, logged, cancellable (Stop button).
- **Autonomy tiers:** minor navigation/drafting alone; sending/commitments need exact-preview approval; money/delete/banking/payment/password/OTP are hard stops.
- **WhatsApp draft flow:** open chat by exact contact name, type the draft, stop before Send; send only after your confirm.
- **Correction learning (pillar 4 seed):** teach corrections in Memory or by typing "No, not like that: ..." in chat; stored locally, deletable, used in chat/task/live prompts.
- **Typed decision layer:** Jev-style Choice/Score/Noul + confidence, implemented locally (no API key, no cost) for autonomy/intent/emotion/sensitivity; provider seam for Jev later.
- **Slang/Hinglish lexicon:** 36KB on-device asset distilled from open-licensed samples (PHINC, COMI-LINGUA, GoEmotions, CLINC150, MASSIVE taxonomy); retrieved into prompts.
- Agent tool steps raised 8 → 12 for multi-step phone tasks.

# Zero Android 0.5 — language and conversation foundations

This upgrade adds a bounded multi-step task runner and web-backed current information to the existing live voice, rigged character and compact Android overlay. It is a signed, installable development build. It has not been qualified for public Play Store release.

## v0.5 foundation changes

First launch/update asks for Hindi or English. The persisted `preferred_response_language` is separate from `input_language=auto` and is used in text, task, research and Live prompts. Phone TTS uses the corresponding locale and rejects a mismatched or unavailable voice. Settings changes apply to new tasks/sessions; changing reply language ends an active Live session. Existing tasks keep their starting settings.

Text replies require strict JSON fields: reply, response_language, emotion, emotion_intensity, memory_candidate, memorySuggestion and an allowlisted action proposal. Unknown fields, invalid values and obvious wrong-script replies are rejected. Script checks are heuristic; Live/research/task language quality needs real provider evaluation. No guaranteed universal multilingual comprehension is claimed.

Eight configurable personality values control warmth, humor, curiosity, playfulness, patience, directness, empathy and formality. Ordinary text context is capped at 24 dialogue messages and 24,000 characters plus 12 approved memories. Memory suggestions still require approval; obvious credential/sensitive markers are suppressed. Existing memories remain editable free text, not a new structured database.

Speech input now uses `STTProvider` and `AndroidSTTProvider`. Input is not forced to the output language. API 34+ language detection/switching is requested, but provider support and installed models determine behavior; older recognizers may use their system default. No-match/empty input or reported confidence below 0.55 yields clarification. Missing confidence is unknown. The Talk button retains review-before-send; live voice retains its separate provider streaming pipeline.

See `FOUNDATION-REVIEW.md` for the requirement-by-requirement review, actual architecture, dependencies, commands, tests and the missing Flutter/FastAPI/PostgreSQL migration. This APK remains the native Java/WebView development app with a user-supplied on-device key; it does not meet the supplied V1 brief's backend-only secret requirement. No Flutter/backend V1 completion is claimed.

## v0.4.1 reliability fixes

- Stopping screen placement no longer shuts down an unrelated active task.
- Research results carry a history generation token. Clearing history, erasing data or changing credentials invalidates in-flight results; a late result cannot repopulate the cleared research store.
- Ordinary chat lookup commits happen on the UI thread, making reset and result delivery ordered. Cancelled results report a cancellation instead of leaving the bridge waiting for a timeout.
- Live callbacks are tied to their original session, preventing delayed status/action/evidence callbacks from affecting a replacement session.
- Local erase reports a storage failure instead of claiming success when the underlying commit fails.
- Added deterministic JVM checks against the real task engine and evidence store with fake Android, storage and transport dependencies. See `VALIDATION.md` for what this does and does not verify.

## Start

Install the supplied v0.5 APK over your existing Zero installation (v0.1–v0.4.1). The package name and signing certificate are unchanged; do not uninstall if you want to preserve your data. Add your own Gemini API key in Settings if one is not already saved. Open Talk → Start live, grant microphone/notification permission, and accept the audio disclosure. Speak after the listening status appears. One session supports repeated turns without tapping, with provider-driven interruption support. Mute, End, the overlay Close Zero control, and the notification Stop control end or pause capture. A session ends after 15 minutes; reconnect explicitly.

For floating mode, open Settings → A little company, less clutter → Allow display over other apps, return to Zero, then Show companion. Start live from the app before switching to another app. The default is a 180 dp tall character, with no permanent bars, status box or action cards. Drag her body to move; tap for a menu that hides after 10 seconds. Use ± or Settings for 120–260 dp sizes. The render window passes touches through; only a small body target (up to 44 × 64 dp) intercepts gestures. A Touch-through option removes even that target. Notification → Controls restores it. Android's maximum obscuring-opacity limit is respected, so the character is slightly translucent. Some apps still reject obscured touches or overlays.

The menu includes Wave, Dance, Calm/Playful, Sit/Stand, Corner, Mute and Close. Sitting pins the character and swings her feet. You can drag her onto a logo or ledge yourself; there is no automatic logo detection or attachment. Full-body idle motions include waves, stretches, steps, hops, looking around and dance gestures. Bone/root interpolation smooths transitions. Reduced-motion mode remains available.

## Optional local screen placement

Enable this explicitly in Settings. A disclosure precedes Android's screen-capture consent. Low-resolution pixels are sampled locally every 3 seconds to score visual contrast near the screen sides. If a materially quieter area is found, the character can move and shrink, at most once every 9 seconds. This is a heuristic, not semantic understanding: blank-looking inputs, buttons or content may still be covered. Dragging pauses automatic moves for 60 seconds; sitting pins her. No screen pixels are saved or uploaded, and Gemini does not see the screen. Capture stops on lock, rotation, user stop, or after 15 minutes. Re-enable with fresh consent when needed. Protected screens may be unavailable. Without screen permission, manual movement and corner docking still work.

## Optional conversation check-ins

A lively, curious persona can ask light follow-ups in English, Hindi or Hinglish. With Occasional playful check-ins enabled, an unmuted live session can ask one question after about 3 quiet minutes. No answer means no repeat check-in until the user speaks; at most 3 are initiated per session. Check-ins cannot trigger tool proposals. Mute, End or disabling the preference stops future check-ins. Common requests for quiet also suppress them for that session. Audio quality and language behavior remain provider-dependent.

## Changes

| Area | Implemented behavior |
|---|---|
| Voice | Gemini Live native audio over WSS; 16 kHz microphone input and 24 kHz output. Five selectable voices; prompts request soft feminine delivery in English, Hindi, or Hinglish. Actual voice quality needs account/device listening tests. |
| Conversation | Continuous turns within a user-started session; interruption messages flush playback. Echo/noise suppression used where available. Text can be sent into the same session. |
| Character | Licensed VRM anime model with a skeleton, gaze, blinking, facial expressions, gestures, and amplitude-driven mouth shapes. Local WebGL rendering capped around 30 fps. |
| Overlay | Compact character-only surface, small draggable body target, temporary menu, optional touch-through and separately consented local screen placement. |
| Actions | Tasks can research, calculate, read local notes/memories/reminders, and propose notes, memories, reminders, HTTPS pages, email/calendar drafts or a share sheet. Writes and app handoffs require exact approval. |
| Current information | Web-backed lookup from Tasks, text chat and live voice; source links, retrieval time and a separate evidence view. Missing source metadata is reported as unverified. |
| Data | Existing encrypted memories, notes, chat and key retained. Revision checks prevent overlay/main writes from silently overwriting one another. |

The old Android phone voice remains optional in Settings and is disabled by default when migrating v0.1. Live failures show an error; they do not silently fall back to that voice. The character's animation is not evidence of feelings or consciousness. There is no wake word, screen understanding, general phone automation, or unrestricted business automation in this build. Tasks use only the tools listed below.

## Task runner

Open **Tasks**, enter a goal, and tap **Start task**. The native service repeatedly asks the model for one validated tool call, executes an allowed read, observes the result, and continues. Every local write or external app handoff pauses for a preview and explicit approval. The preview shows the exact recipient, text, URL or calendar timestamps. Skip declines that action; Cancel stops further work. Read the step log to see what actually happened.

Supported tools:

| Read tools | Approved actions |
|---|---|
| Search public information with evidence | Save a note or memory |
| Read device date/time and timezone | Schedule a local inexact reminder |
| Calculate arithmetic with parentheses | Open a public HTTPS URL |
| Read matching local notes/memories and reminders | Open an email draft, calendar editor or Android share sheet |

One task runs at a time, with at most **8 tool steps, 3 searches and 10 minutes**, including approval wait time. There is no shell, arbitrary code execution, AccessibilityService automation, account login, inbox/CRM access, booking, payment or automatic message sending. The user must finish email/calendar/share actions in the destination app. `needs_user` records these handoffs; it does not assert delivery or a saved event. Denied, failed or unverified steps make the result `partial`. Missing information can produce `needs_input`; edit the goal and start a new task. Completed effects are not rolled back by cancellation.

The service can continue while the app is in the background, subject to Android/OEM process limits. **Stop Zero** and notification **Stop** also cancel the active task. Tasks do not resume automatically after process death; saved pending actions are never replayed. A notification opens Zero, where Tasks shows progress and pending approvals. Live voice can propose a task with on-screen approval, then reports its terminal status while that voice session remains active.

Examples: “Calculate (2400 + 850) / 5 and save the result as a note”; “Research current Android release information and prepare a short note with sources”; “Draft an email to the exact address I provide; show me the complete draft first.” Reminder timing is inexact; calendar handoffs need explicit start/end times.

## Current information

Use **Tasks → Current information**, select **Search the web for this reply** in Talk, or ask a fresh-information question (English/Hindi keyword routing). During live voice, the model can call `web_lookup` and `get_time`; the latest web evidence is available from **Latest web sources**. Voice permits at most 3 lookups per session. Search is request-based, not a continuously updated feed or guaranteed real-time market/availability service.

The current lookup implementation opens a short Gemini Live session with the built-in Google Search tool. It sends the query, receives a transcript and grounding metadata, and discards generated audio; it captures no microphone or screen input. The app stores retrieval time, returned source links, grounded passages where supplied, and provider Search suggestions. Results without source metadata are explicitly unverified and their unsupported answer is withheld. A sourced result still needs judgment: retrieval time does not establish the age or accuracy of the source.

Defaults: `gemini-3.5-flash-lite` for task planning and `gemini-3.8-live` for research. Both are editable in Settings. The Live search route was chosen because the checked provider pricing lists an eligible free tier there, whereas text-model Google Search grounding has different eligibility. Account access and quotas still apply. This app does not enable billing or silently switch to a paid fallback; it also cannot prevent provider charges on a project where the user has enabled billing. A valid key, model access and an actual grounding response must be verified on-device. Missing metadata or access produces an error/unverified result, not fabricated evidence.

Search suggestion widgets are displayed in an isolated sandbox. Native source views do not expose the app bridge and permit only user-triggered HTTPS navigation. Web content and local text are model data, not executable tool instructions. The planner is still fallible: inspect consequential action previews. Public-release work includes reviewing grounding presentation, retention and reuse against the provider's current terms.

## Privacy and budget

Microphone audio is continuously sent to Google during an active unmuted session, including over other apps; nearby speech can be captured. Approved memories are included at session start. Raw audio is not written to storage. Live transcripts remain in the active service's memory and are not added to the saved text history. An accepted memory/note is saved locally. Existing text chat sends up to 24 recent dialogue messages within a 24,000-character budget and up to 12 approved memories; standalone notes are not included in ordinary chat. Tasks can read relevant local notes, memories and reminders and send those tool results to Gemini to complete the requested goal. Task and research history are encrypted locally, limited to the latest 10 records each. The Tasks screen can clear this history; completed notes and reminders remain until separately removed.

Keys and local data use Android Keystore-backed AES-GCM; OS backup is disabled. There is no analytics, app-owned server, or cloud sync. Optional screen analysis stays entirely on this device; it has its own permission and visible foreground session. Clearing data or uninstalling removes local data. Deleting local data does not retract prior provider requests. Free-tier availability and quota depend on the Google project and can change; unlimited free voice is not promised. Review Google's current data-use terms before sharing private content.

The default Live model is `gemini-3.8-live`; the model name is editable for provider changes. Existing text model settings are retained. Quota or model-access failures are displayed. No billing account is enabled by this app.

## Build

Java 17, Android platform 36, Build Tools 35.0.0, Gradle 8.13, Android Gradle Plugin 8.11.1. Minimum Android API 26. The checked-in web bundle and Android JARs allow a native rebuild without rebuilding JavaScript.

```sh
gradle :app:assembleDebug :app:lintDebug
```

No wrapper binary is checked in. Generate one with `gradle wrapper --gradle-version 8.13` if desired. The GitHub Actions workflow builds with these versions; it uses a different debug signing certificate unless you configure your own secure signing. Never publish the private signing backup.

The supplied APK was built with:

```sh
python3 scripts/build-local.py \
  --build-tools /path/to/android-sdk/build-tools/35.0.0 \
  --android-jar /path/to/android-sdk/platforms/android-36/android.jar \
  --keystore /private/path/zero-development.keystore \
  --output /path/to/Zero-Android-v0.5.apk
```

Reusing the original private key is required for an in-place update. The script creates a development key if the specified path does not exist; that new key cannot update your existing installation. Production signing must be arranged separately.

To modify the avatar renderer, run `npm ci` in `web/`, then from the project root:

```sh
web/node_modules/.bin/esbuild web/avatar.js --bundle --minify --format=iife --target=chrome90 --outfile=app/src/main/assets/avatar.bundle.js
```

Source locations: `LiveSession.java` handles PCM/network/audio focus; `LiveProtocol.java` creates provider messages and validates actions; `CompanionService.java` owns the session; `FloatingCharacter.java` owns the separate render/body/menu windows; `ScreenPlacement.java` samples local screen pixels; `PlacementPlanner.java` scores low-detail regions; `AssetWebView.java` serves only local assets from `https://zero.local/`; `web/avatar.js` animates the VRM. Network page loads are blocked. User-tapped HTTPS source links open externally; remote pages never load in the bridge-enabled app WebView. Search suggestion HTML is isolated without JavaScript or native bridge access. Blob access is permitted only for local model textures. API keys are never returned to JavaScript.

## Tests and release work

See `VALIDATION.md` for executed checks and phone-test steps, `RELEASE-READINESS.md` for remaining public-release work, and `ASSETS.md` for attribution. The supplied signing certificate is for personal development.

References checked October 8, 2026:
- https://developer.android.com/reference/android/speech/RecognizerIntent
- https://developer.android.com/reference/android/speech/RecognitionListener
- https://ai.google.dev/gemini-api/docs/generate-content/structured-output
- https://ai.google.dev/gemini-api/docs/google-search
- https://ai.google.dev/gemini-api/terms
- https://developer.android.com/media/grow/media-projection
- https://developer.android.com/reference/android/view/WindowManager.LayoutParams
- https://ai.google.dev/gemini-api/docs/live-api
- https://ai.google.dev/gemini-api/docs/ephemeral-tokens
- https://ai.google.dev/gemini-api/docs/pricing
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/build/releases/agp-8-11-0-release-notes
