# Zero 0.5 validation — October 8, 2026

## Executed checks

- Java sources compile against official Android API 36; APK resources and DEX build for minimum API 26. Version code 6, version 0.5.0. APK signature verification passes v2/v3.
- Same package and development signing key as v0.1–v0.4.1. Certificate SHA-256: `3a8f6b31aca9218ed8f166160b3cda095bde3eee66cc030c3f947d90dcee33ad`.
- Thirteen Node core tests passed, including freshness routing and evidence-ID persistence. Four motion tests cover full-body articulation, seated knees/feet, reduced motion and return-to-idle gesture envelopes. An abrupt wave transition found by the test was corrected.
- Native JVM tests passed for Live setup, action allowlist/bounds and the local placement algorithm: less-detailed side preference, stable existing position, portrait/landscape bounds and invalid input.
- Playwright mock-bridge tests passed: real VRM and texture load, transparent WebGL clear color, head/mouth rig, dancing leg pose and seated pose, 390/320px layout, existing memory/note/chat flows, approval-before-action, live controls, typed live input, sitting/placement controls, disabling check-ins, reset. Browser errors fail the test.
- Main preview and transparent dance/sitting renderer screenshots inspected. Native overlay windows are not represented by the browser test; their behavior needs phone verification.

## v0.4 checks

- JVM protocol tests passed for allowlisted tools, argument rebuilding, unsupported shell/send actions, explicit email syntax, reminder bounds, unsafe URLs, arithmetic parsing/division by zero, source normalization and suppression of unverified answers. Search widget HTML is removed from model-facing results.
- Browser tests with a fake native bridge passed for Tasks navigation, writes waiting for approval, approval/denial, cancellation, research source links, isolated Search suggestion frames and fresh-information chat routing. These verify UI contracts, not the real provider or native service execution.
- Native Java compilation includes the task engine, HTTP/WebSocket clients, service integration, evidence Activity and live function handling. APK signature verification passes.
- Code paths cover exact task/approval identifiers, bounded execution, expiry, process-interruption records, cancellation and reset coordination. These lifecycle behaviors still require device-level testing; no native instrumentation test was run.

## v0.4.1 executed regression checks

`AgentEngineTest` runs the actual `AgentEngine`, `AgentProtocol`, `SafeCalculator`, `ResearchEvidence` and `ResearchStore` on the JVM. Transport, Vault storage and the small Android API surface are explicitly replaced by test fakes; no network, Android Keystore or real app editor is used. All **32 checks** passed, including cleanup assertions.

Covered behaviors: no write before approval; stale and duplicate approval rejection; denial leaves notes untouched; expired approval cannot execute; a deliberately late planner response after cancellation cannot overwrite a new task; process restart marks an applying task interrupted with no replay; email drafts remain handoffs requiring user completion; 8-tool and 3-search limits; missing evidence remains unverified; clearing history/resetting invalidates old results while a new lookup can save.

The native APK compiles with the service/activity/voice lifecycle fixes. Session callback isolation and screen-placement/task coexistence still need device testing; this JVM harness does not instantiate the Android service or simulate the OS.

## v0.5 foundation checks

- JavaScript syntax checks and 17 Node core/motion tests passed. New cases cover independent persistent response language, legacy Hindi migration, strict response/emotion/action validation, obvious wrong-script rejection, conservative memory suggestions, context character budgets and bounded personality values.
- `LanguagePolicyTest` passed: persisted-language precedence, input/output separation, phone TTS locale selection, Hindi clarification, reported/unknown confidence handling, and language instructions in Live/task prompts. This tests policy, not Android audio APIs or real model comprehension.
- Mock-bridge browser tests include first-launch setup, preference persistence across page reload, English input receiving a fake Hindi provider reply, and personality controls. Actual Android restart and provider-language quality remain unverified.
- Native adapter and all modified Java code compile against Android API 36. Recognition language-switch support is device/provider-dependent; no STT result was recorded here. Live/research/task language adherence is prompt-based and remains unverified. No Flutter/backend/database was built.

## Not executed here

Real Android installation/update, transparent WindowManager touch routing, notification actions, screen-capture consent/lifecycle, OEM background limits, battery/thermal behavior, GPU/WebView rendering, API audio and check-in delivery, microphone echo/interruption, Bluetooth audio, reminder delivery, Gradle/lint/Actions, and Play review. No phone/emulator or user API key was used in these checks. In particular, task planning/tool sequencing, Live Google Search grounding metadata, voice tool calls, evidence widgets in Android WebView, background task lifecycle, app handoffs, approval races and data reset were not exercised against a real Android device/provider. A signed APK and mock UI passing are not proof of these integrations on a device.

## Reproduce

```sh
node --test tests/core.test.cjs tests/motion.test.cjs
node tests/ui.test.cjs
python3 scripts/test-native.py --json-jar /path/to/json-20240303.jar
```

UI tests require Playwright/Chromium; set `ZERO_TEST_BROWSER` if needed. Compile `PlacementPlannerTest.java` with `PlacementPlanner.java` using Java 17; it needs no Android runtime. The native test script and protocol tests require an external test-only `org.json:json:20240303` JAR. Do not bundle that JAR into the APK.

## Phone acceptance check

1. Update over v0.4 without uninstalling. Check existing data, show companion and verify there are no permanent dark bars.
2. Drag her torso; tap to open controls. Wait 10 seconds for auto-hide. Resize down to 120 dp. Tap/scroll the underlying app in transparent margins, around her and across the rest of the screen.
3. Enable Touch-through. Confirm all touches reach the app, then use notification → Controls to restore dragging. Test with a keyboard, rotation, browser, launcher and an app that blocks overlays.
4. Try Wave, Dance, Calm and Sit. In Sit, drag her over a logo or ledge. Confirm pinned placement and foot movement; use Stand to resume idle gestures.
5. Enable local screen placement. Cancel consent first and verify no capture. Enable again; switch between sparse/dense pages. Confirm moves are infrequent, bounded, and disabled for a minute after dragging. Check notification/system stop, screen lock, rotation and 15-minute cleanup. If capture is blocked or placement is unhelpful, turn it off.
6. In a live voice session, test English/Hindi/Hinglish, mute/stop, interruption, and a quiet period with check-ins enabled. No reply should mean no repeated questioning. Disable check-ins and ensure no new prompts. Idle questions must not create actions.
7. Approve/dismiss a proposed action in the temporary menu or app. Verify there is no action without approval. Test network loss, calls and audio focus changes.

8. In Tasks, request arithmetic followed by a note. Before approval, check that no note exists. Approve once and verify exactly one note. Repeat with Skip and Cancel; no declined/pending write may occur. Try a stale approval, service stop, expiry and process kill; no action may replay automatically.
9. Request current information in Tasks, ordinary chat and live voice. Inspect source URLs, retrieval time and provider Search suggestions. Test quota errors, no source metadata and network loss; Zero must not label an unsupported answer as verified. Verify a live answer in both English and Hindi.
10. Try an email/calendar/share draft. Inspect the exact preview, decline once, then approve another. Verify the editor opens and Zero reports a handoff, not sending/saving. Test without a compatible app installed.
11. While a task is running, stop screen placement; confirm the task remains active. Restart live voice immediately after stopping it and verify delayed callbacks from the old session cannot affect the new session. Cancel while a lookup/planning request is active; clear history and erase all data. Confirm there is no late result that repopulates erased data. Change API keys during an active task and check cancellation. Confirm already completed notes/reminders remain after task cancellation.

Report device model, Android version and the visible issue. Do not share API keys or screenshots containing private content.
