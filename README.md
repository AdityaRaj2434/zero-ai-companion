# Zero — AI Voice Assistant & Companion

Zero is a hands-free AI companion and personal assistant for Android. Speak naturally in Hindi, English, or Hinglish, and Zero operates the phone for you: it reads the screen, acts one step at a time, verifies each step, and only then reports the work as done.

> **Status:** Private test phase. Not publicly released.
> **Latest test build:** Zero Test `0.7.9-test` (on-device verification in progress)
> **Stable baseline:** Zero `0.4.x`, kept untouched.
> **Live dashboard:** [Zero Dashboard](https://muse.ai/s/zero-0-6-0-test-dashboard-gs7qiw2xp8xzxi/OMF2VENzkPq00rK97E8q76wugrIR5EuLtNAFiLCk9mA) — current version, timeline, checklist, and retest script, updated with every build.

---

## Highlights

- **Voice-first control.** Enable talking mode, put the phone down, and give instructions by voice.
- **Hindi / English / Hinglish.** Understands mixed and scrambled speech, and asks again when confidence is low.
- **Verified actions.** Every step is observed on screen before it counts as done. A fired intent or a tapped button is not success.
- **Safety by design.** Money, passwords, OTPs, banking, deletion, and security checks always stop for the user.
- **Learns from corrections.** Voice or text corrections become stored rules that Zero applies next time.
- **Companion personality.** Warm, Hindi-first conversation with memory and mood, not robotic command replies.

---

## How It Works

Every task runs through the same loop:

1. **Listen.** Speech is transcribed, known names and corrections are applied, and unclear input triggers a clarifying question.
2. **Understand.** Zero extracts intent, app, recipient, content, and slots. Compound commands become ordered steps.
3. **Check autonomy.** Each step is classified by how much freedom Zero has (see below).
4. **Observe.** The Accessibility tree is the source of truth. Sensitive content is redacted from snapshots.
5. **Act once.** Zero performs one bounded action.
6. **Verify.** Zero re-observes the screen and checks for evidence (correct app, correct recipient, draft present, send receipt).
7. **Report.** Zero speaks only what was verified. Unknown outcomes stay unknown and are never auto-retried.

### Autonomy tiers

| Tier | Behaviour | Examples |
|---|---|---|
| **Act alone** | Low-risk, reversible | Open apps, navigate, search, scroll, draft messages |
| **Confirm first** | Commitments | Meeting times, deal terms, promises, sending generated content, bookings |
| **Always stop** | Sensitive | Payments, UPI, banking, deletion, passwords, OTP, PIN, CAPTCHA |

Models can propose actions. They cannot grant themselves permission.

---

## Capabilities

| Area | What Zero can do |
|---|---|
| **Voice & chat** | Realtime voice via Gemini Live, text chat with memory, floating companion overlay |
| **Phone operation** | Open apps, tap labels, scroll, type drafts, explain the current screen, wait for unlock and resume, stop or cancel |
| **WhatsApp** | Open and search chats, draft messages, send after explicit voice confirmation, in-app camera capture, attach latest gallery photo |
| **Chrome / web** | Open tabs, search, read pages and answer from evidence, explore bookings and stop before payment |
| **Camera** | Open camera, switch front/rear, capture photo, video mode |
| **Instagram** | Open app, classify DM vs Home, Reels navigation |
| **Memory** | Approved memories, correction learning, screen rules, reflection rules |
| **History** | Session history with per-step timings and screen evidence, exportable for debugging |

---

## Architecture

| Layer | Responsibility |
|---|---|
| **Voice** | Gemini Live realtime voice, Android speech/TTS fallback, Hindi/Hinglish language policy |
| **Operator** | Android `AccessibilityService`, observe → check → act → verify loop, screen classification, loop breaker, cancel epoch |
| **Coordinator** | Single owner of task state. Planner proposes, operator acts, verifier checks, narrator speaks |
| **Safety** | Autonomy tiers, fail-closed recipient identity gate, expiring send tokens, unknown-outcome quarantine |
| **Character** | WebView layer with Three.js / VRM for the companion avatar |
| **Storage** | Encrypted on-device storage for keys, memories, history, and rules |

**Tech stack:** Native Android (Java), Android Accessibility Service, Gemini Live API, WebView + Three.js / VRM.

**Vision policy:** The Accessibility tree is primary. Pixel vision is a consent-gated fallback for opaque WebView surfaces only. It is never used inside WhatsApp, banking, OTP, or other sensitive flows.

---

## Safety & Privacy

- User authority is final. Personality never overrides safety.
- Recipient identity is fail-closed. A mismatch aborts, revokes approval, and never claims "sent".
- Unverified functionality is never reported as working.
- No banking, payment, password, or OTP automation. No CAPTCHA or security-check bypass.
- No screenshot upload without explicit consent.
- The user's API key stays on device. No secrets live in the repository.
- History and memories are user-controlled and deletable.

---

## Current State

**Working well**
- Hindi companion conversation
- Opening WhatsApp, Camera, Instagram, and Chrome
- Front camera, photo capture, video mode
- WhatsApp draft and send in verified paths
- Honest stops on security checks

**In progress**
- Screen understanding on complex surfaces
- Permission dialogs and precise control targeting
- Gallery and album navigation
- Instagram Reels and account switching
- Booking flows with dynamic WebView controls
- Duplicate-speech and filler suppression

---

## Roadmap

| Phase | Focus |
|---|---|
| **A. Reliability core** | Recipient identity gate everywhere, verified outcome per step, single narrator, hard cancel |
| **B. Screen intelligence** | Per-app playbooks, permission and count targeting, consent-gated pixel fallback |
| **C. Compound tasks** | Multi-step WhatsApp, Chrome, booking, and camera flows. Per-person drafting. Voice notes |
| **D. Learning & memory** | Correction accuracy, screen-rule learning, approved long-term memory |
| **E. Emotion & presence** | Mood state, character expression, check-ins |
| **F. Friends beta** | Dummy-recipient soak tests, multi-device checks, policy review |
| **G. Public readiness** | Optional wake word, Play Store accessibility-policy compliance, privacy and data-deletion readiness |
| **H. Local intelligence** | On-device small language model (SLM) for offline, private operation (exploratory) |
| **I. Gaming companion** | Screen-aware AI that can play and assist in games (exploratory) |

---

## Future Vision

These directions are planned research, not shipped features.

### On-device SLM
- Move core reasoning from cloud APIs to a **local small language model** running on the phone.
- Goals: **privacy** (screen content and memories never leave the device), **offline use**, **lower latency**, and **no per-request API cost**.
- Likely approach: a hybrid. The local SLM handles intent parsing, screen classification, and routine tasks. Cloud models are used only as an optional fallback for hard reasoning.
- Same safety rules apply: the model proposes, the coordinator and verifier decide.

### AI gaming companion
- Let Zero **play games by analysing the screen**, using the same observe → decide → act → verify loop.
- Because most games expose no Accessibility tree, this relies on the **consent-gated pixel vision** path (screen capture, object and state recognition) rather than UI labels.
- Possible modes: assist and coach, play turn-based or casual games, and co-play as a companion with voice commentary.
- Constraints: explicit user consent for screen capture, no use in games or modes that prohibit automation, and no use inside sensitive apps.

---

## Development Process

- Every build passes a written user-journey checklist (install, key entry, voice commands, WhatsApp draft, correction learning, safety refusal). Anything unverifiable is labelled **UNVERIFIED**.
- Builds are tested on a real phone, and the session history is reviewed as evidence before the next version.
- Zero Test updates in place. The original app is never modified.
- Code is pushed to GitHub only for phone-verified versions.

---

## Project Goal

**Understand the task. Check the screen. Act carefully. Verify truthfully. Learn from mistakes.**
