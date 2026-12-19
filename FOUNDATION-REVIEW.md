# Zero — foundation brief review and v0.5 handoff

## Decision and scope

The request combines two different milestones: an agentic companion with current information, and a new Flutter V1 that explicitly excludes advanced agents and avatars. This update treats the supplied V1 brief as a foundation checklist for the existing Zero application. It preserves the existing Android companion, bounded tasks and research features. It does not silently replace them with a new Flutter app.

**The pasted Flutter/FastAPI/PostgreSQL V1 is not complete.** The supplied v0.5 is a signed development update to the existing Java/WebView Android app. No V2 migration or new autonomous phone-control feature was started.

## What was important to add now

1. **One response-language preference.** First launch/update asks for Hindi or English. `preferred_response_language` persists independently of `input_language = auto`. Settings can change the reply language. Legacy Hindi preferences seed the choice. Language is shared across text, task planning, web lookup, live voice and optional phone TTS. Changing the preference ends an active live session so the next session uses the new prompt. Already-running tasks keep the settings captured at their start.
2. **Stricter replies.** Typed conversation requires a complete structured response with reply, response language, emotion, intensity, memory-candidate flag and an allowlisted action proposal. Unexpected fields, unsupported actions, malformed JSON, invalid intensity and a wrong language declaration are rejected. A basic script check rejects obvious English-only responses when Hindi is selected and vice versa. This is a heuristic, not proof of language quality or factual correctness. Live audio and research/task answers receive the selected-language instruction; real provider adherence still needs evaluation.
3. **Configurable personality.** Warmth, humor, curiosity, playfulness, patience, directness, empathy and formality are bounded 0–1 settings. They affect the text/live/task prompts. They describe conversational style, not consciousness.
4. **A bounded context strategy.** Ordinary text conversation sends at most 24 recent dialogue messages within a 24,000-character budget, plus at most 12 approved memories. This limits request growth while retaining recent follow-ups. It does not provide unlimited recall, summarization or semantic memory retrieval.
5. **Speech-recognition boundary.** The app talks to an app-owned `STTProvider` interface. `AndroidSTTProvider` uses the installed Android recognizer and returns text, detected language when supplied, optional confidence and errors. Reported confidence below 0.55 leads to a localized clarification. Missing confidence stays unknown; it is never fabricated. The threshold needs empirical tuning.
6. **TTS language checks.** The selected response language controls the phone TTS locale. An unavailable language or a selected voice in a different language causes an explicit error. Voice choices are filtered by language. Existing Stop/Mute/End controls remain.

The existing agent runner still provides research, arithmetic, local notes/memories/reminders and approved browser/email/calendar/share handoffs. It is not “any task on any app.” Access to additional services requires their supported APIs, account authorization and separate execution receipts. Email/calendar/share handoffs are not verified sending or saving.

## Current architecture

| Layer | Implemented now |
|---|---|
| Android UI | Local HTML/CSS/JavaScript in a restricted WebView, served from local assets |
| Conversation rules | `core.js`: normalization, language/personality, context budget and strict typed-reply validation |
| Native app bridge | `MainActivity.java`: lifecycle, permissions, encrypted storage and provider calls |
| Speech input | `STTProvider.java` → `AndroidSTTProvider.java` |
| Shared response policy | `LanguagePolicy.java`, used by Live/task/research prompts and speech clarification |
| Streaming voice | `LiveSession.java` + `LiveProtocol.java`, Gemini Live-specific adapter |
| Agent | `AgentEngine.java`, `AgentProtocol.java`, bounded local tools and exact approvals |
| Current information | `ResearchClient.java`, `ResearchEvidence.java`, `ResearchStore.java`, `EvidenceActivity.java` |
| Persistence | Android Keystore-encrypted local Vault; no PostgreSQL server |
| Character/overlay | Existing local VRM renderer and Android foreground overlay service |

Provider code is partially isolated, but the whole system is not vendor-neutral. Ordinary text still constructs Gemini request schemas; Live and research are Gemini-specific. STT is now behind a used interface. There is no completed cross-platform `LLMProvider`, `TTSProvider` or `MemoryProvider` layer yet. Creating unused interfaces alone would not complete that migration.

## V1 requirements: evidence and gaps

| Requirement from the brief | Current status |
|---|---|
| Android app launches | APK compiles/signs; device launch not verified here |
| First-launch language choice | Implemented; mock-bridge UI test passed |
| Preference survives restart | Serialized state/reload tests passed; real Android restart still needs testing |
| English input → Hindi reply | Policy, validator and mocked UI path tested; live provider behavior not tested |
| Hindi input → Hindi reply | Policy implemented; actual provider test outstanding |
| Telugu input → Hindi reply | Same response policy; STT language support depends on installed recognizer/models |
| Unclear speech → clarification | Implemented for empty/no-match and reported low confidence; unknown confidence remains unknown |
| Text conversation | Existing path retained with stricter validation; provider access still needs a key/device test |
| Voice conversation | Existing Gemini Live plus review-before-send phone STT; not a new shared FastAPI voice/text backend |
| TTS and interruption | Existing playback/stop controls with language checks; physical audio behavior unverified |
| Short-term context | Count and character budgets tested; real model follow-up understanding unverified |
| Conservative long-term memory | User-approved local text memories retained; obvious sensitive suggestion markers suppressed; no structured category/key/value repository yet |
| Emotion schema | Implemented for typed replies; does not certify genuine feelings or human-like behavior |
| Failure handling | Existing timeouts/errors plus strict response and STT checks; no crash-free claim |
| Backend-only secrets | **Not met:** user-supplied API key remains encrypted on the phone |
| Flutter / Material 3 frontend | **Not implemented** |
| FastAPI modular monolith | **Not implemented** |
| PostgreSQL migrations | **Not implemented** |
| Fully vendor-neutral AI providers | **Partial**, as described above |
| Automated tests | Executed checks listed below; no real provider integration test |
| Android production release build | Signed development APK produced; production AAB/Play signing/lint/device qualification outstanding |

## Most important production migration

Before a public release, replace mobile provider credentials with an authenticated backend. An encrypted user-supplied key in a private prototype is not equivalent to keeping secrets server-side. The current source/APK contains no bundled real API key, but the user enters and stores their own key at runtime.

A suitable future target is the requested Flutter app → HTTPS/WebSocket → one async FastAPI service → PostgreSQL. Keep conversation, profile/language, memory and provider modules in one service. No Redis, Kafka, Kubernetes or microservices are justified by the current scope.

That migration needs:

- Authentication, per-user authorization, request limits, spending limits and cancellation.
- Server-side provider credentials via environment variables/secret storage; a checked `.env.example` containing placeholders only.
- Provider-neutral request/response contracts and real adapters with documented cancellation/error behavior.
- A common conversation pipeline for voice transcripts and typed messages, plus ordered stream events for listening/thinking/speaking/error.
- A local-data migration path, explicit cloud-storage consent, retention/account deletion and log redaction.
- Provider/device integration tests and bilingual evaluation before declaring acceptance.

These are missing implementation modules, not deployed services. Completing them requires an explicit platform migration, verified Flutter/Python dependency selection, an Android SDK/build environment for Flutter, a PostgreSQL test instance and real provider/account testing. No backend URL or service credential has been invented.

## Proposed database design — not an executed migration

| Table | Purpose and suggested core fields |
|---|---|
| `users` | `id`, verified authentication subject, creation/deletion timestamps |
| `companion_profiles` | `id`, `user_id`, name, bounded personality fields, schema version |
| `conversation_sessions` | `id`, `user_id`, start/end timestamps, context-summary version if introduced |
| `messages` | `id`, `session_id`, role, text, source type, created time, client request ID, delivery status |
| `memories` | `id`, `user_id`, category, key, value, source message, explicit approval time, retention fields |
| `user_settings` | `user_id`, preferred response language, input-language mode, voice and privacy preferences |

Future migrations should enforce ownership foreign keys, uniqueness/idempotency where needed and valid language/category values. Do not introduce a vector database until retrieval requirements justify it. No database has been created for this update.

## Dependencies and build result

No new external runtime package was added for these changes. Existing pinned dependencies: Three.js 0.180.0, three-vrm 3.5.5, esbuild 0.25.12, OkHttp 4.12.0, Okio 3.6.0, Kotlin standard libraries 1.9.10, JetBrains annotations 13.0. Android compile/target API 36, min API 26; Java 17 build environment, AGP 8.11.1 and Gradle 8.13 configuration. Flutter, FastAPI, Pydantic and PostgreSQL versions are deliberately not claimed or locked because those components were not added.

The supplied APK uses the existing development certificate and can be installed over earlier Zero versions. Do not uninstall if you want to preserve local data. This is not a Play Store-qualified release.

## Executed validation and remaining limits

- JavaScript syntax checks passed.
- 17 Node tests passed: core behavior, language separation, schema validation, context budgets, personality bounds and existing motion checks.
- Native JVM protocol/language/placement tests and 32 actual engine/store checks passed. Android, transport and storage are faked for the engine test.
- Browser UI checks cover onboarding/reload persistence, English-input/Hindi-response using a fake provider, personality settings and the existing conversation/task/research flows.
- Native Java/resources/DEX compilation and APK signature verification passed.
- Gradle lint, production AAB, real Android installation, speech recognition, actual Hindi/English/ Telugu comprehension, voice quality, provider grounding and backend integration were not executed. No phone/emulator or API key was used.

Official Android documentation says automatic detection/switching extras require API 34 and can be ignored by the recognizer; required language models must be installed. Older devices use the recognizer's configured default when no input language is forced. This build does not guarantee universal automatic Indian-language STT.

## Commands

From the extracted `zero-android` directory:

```sh
node --check app/src/main/assets/core.js
node --check app/src/main/assets/app.js
node --test tests/core.test.cjs tests/motion.test.cjs
python3 scripts/test-native.py --json-jar /path/to/json-20240303.jar
node tests/ui.test.cjs
```

UI tests need Playwright/Chromium; set `ZERO_TEST_BROWSER` for a specific Chromium binary. The test-only `org.json` JAR is not part of the APK. No real provider key is needed by these mocked tests.

```sh
python3 scripts/build-local.py \
  --build-tools /path/to/android-sdk/build-tools/35.0.0 \
  --android-jar /path/to/android-sdk/platforms/android-36/android.jar \
  --keystore /private/path/zero-development.keystore \
  --output /path/to/Zero-Android-v0.5.apk
```

Reusing the original private signing key is necessary for an in-place update. Never commit or redistribute it. Alternatively, with the configured SDK/Gradle environment: `gradle :app:assembleDebug :app:lintDebug`. This Gradle/lint command is provided for reproduction; it was not executed here. There is no backend/database start command because those services have not been implemented.

Official references checked for the implemented APIs:

- https://developer.android.com/reference/android/speech/RecognizerIntent
- https://developer.android.com/reference/android/speech/RecognitionListener
- https://developer.android.com/reference/android/speech/SpeechRecognizer
- https://ai.google.dev/gemini-api/docs/generate-content/structured-output
