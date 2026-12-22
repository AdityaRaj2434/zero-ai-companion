# Zero — AI Voice Assistant & Companion

- **Zero is a mobile-only Android AI companion and personal assistant** being built by **Aditya Raj**.
- **Current status:**
  - **In production / active development**
  - **Private test phase** — not publicly released yet
  - **Latest test build:** Zero Test **0.7.9-test** (phone verification in progress)
  - **Original stable app:** Zero **0.4.x** — kept untouched as the working baseline
  - **Development app:** Zero Test — updated in place, no new app/package for each version
- **Core idea:**
  - Enable voice/talking mode, keep the phone away, and give work by voice without touching the phone.
  - Zero should understand scrambled Hindi / English / Hinglish instructions, understand the real intent, check the screen, act step by step, verify every step, and only then claim the work is done.
  - Zero should work like a real personal assistant — not a yes/no assistant.
  - Minor decisions are taken by Zero herself.
  - Commitments are confirmed before finalising.
  - Money, deleting, passwords, OTPs, banking, payments, and sensitive actions always stop for the user.

---

## Vision

- **Hands-free phone operation**
  - Open apps by voice.
  - Search inside apps.
  - Open specific chats, pages, tabs, and screens.
  - Type, attach, capture, scroll, tap, and verify — step by step.
- **Humanlike conversation**
  - Natural Hindi-first talking style, restored from the original Zero 0.4.1 soul.
  - Devanagari Hindi for routine narration.
  - Warm companion tone, not robotic command responses.
  - Understands Hindi, English, and Hinglish mixed speech.
- **Personal assistant judgement**
  - Understand whether a person is a client, friend, family member, or professional contact from context and history.
  - Text in the user's own style and language for that person.
  - Reply properly when the other party answers.
  - Use a voice note or call as herself when text is not enough.
  - Clarify, explain, finalise, and close the task where allowed.
- **Identity split**
  - **Text messages:** first person as the user, in the user's style.
  - **Voice notes / calls:** as Zero herself, the assistant — never impersonating the user's voice.
- **Learning**
  - Learn from voice corrections first.
  - Then manual text teaching, explanations, and sample do/don't examples.
  - Remember approved memories, screen rules, corrections, and reflection rules.
  - Get better day by day from mistakes — without repeating the same mistake silently.
- **Emotion**
  - Understand and show emotions through voice, mood, character, and conversation.
  - Playful check-ins and companion presence, not only task execution.
- **Wake word**
  - Loved for the future — JARVIS / FRIDAY / EDITH style.
  - **Version 1:** switch / talking mode only.
  - Wake word is planned near the end, optional and consent-based.

---

## Five Product Pillars

- **1. Humanlike conversation**
  - Hindi soul, natural voice, memory, personality, emotion.
  - Preferred response language stays persistent.
  - Low-confidence speech asks again instead of guessing.
- **2. Tasks and phone operation**
  - Open apps and simple instructed tasks first.
  - Compound tasks later: one spoken command, many verified steps.
  - Example: open WhatsApp, open a specific chat, attach the latest gallery picture, write specific content, and send — at once, with safety gates.
  - Example: open a new Chrome tab, search Barbeque Nation, check a specific location, people, and time, and report whether a table is available.
- **3. Voice notes like a real human**
  - When text is not understood, send or prepare a voice note as Zero herself.
  - Calls on behalf of the user are a later, carefully gated capability.
- **4. Self-correction through teaching**
  - User correction becomes a stored rule.
  - Screen teaching: if Zero does not understand a screen, she searches the internet, else says she does not know and asks.
  - Once learned, she applies the rule herself next time.
- **5. Emotion and presence**
  - Mood-aware replies, character overlay, check-ins, and companion behaviour.
  - Emotion never overrides safety, truthfulness, or user authority.

---

## Detailed Workflow

### 1. User gives a command

- User enables talking mode.
- User speaks naturally, even in a scrambled way.
  - Example: “WhatsApp खोलो”
  - Example: “Maulik bhai ka chat kholo, photo lo, caption likho, bhej do”
  - Example: “Chrome me Barbeque Nation Attapur search karo, 4 logo ke liye 8:30 table check karo”
- Zero listens with Hindi/Hinglish speech understanding.
- Known names and corrections are applied before intent parsing.
- Low-confidence or unclear speech triggers a clarification question.

### 2. Understand the task

- Zero extracts:
  - Intent
  - App / surface
  - Person / recipient
  - Content / payload
  - Time, place, count, and other slots
  - Whether the user explicitly authorised sending / committing
- Compound commands are decomposed into ordered steps.
- The plan is echoed back in simple Hindi when useful.
- Discussion or background speech does not execute tasks.
- Negation and cancel words stop work — they are never parsed as app names.

### 3. Check autonomy and safety

- **Minor actions — Zero acts alone:**
  - Open apps
  - Navigate
  - Search
  - Scroll
  - Draft messages
  - Routine replies within approved style
- **Commitments — confirm first:**
  - Meeting time
  - Price / deal terms
  - Promises
  - Sending generated content
  - Booking confirmation
- **Always stop:**
  - Money / payment / UPI / banking
  - Delete / destructive actions without explicit gated confirmation
  - Password / OTP / PIN / CVV
  - Sensitive personal data
  - Security checks / CAPTCHA bypass
- Models can propose actions; models cannot grant themselves permission.

### 4. Observe the screen

- Before acting, Zero observes the current screen.
- Accessibility tree is the primary source of truth:
  - Foreground app / package
  - Screen classification
  - Visible labels
  - Tappable elements and bounds
  - Focused field
  - Dialogs, choosers, locks, and permission prompts
- Sensitive content is redacted:
  - Passwords
  - OTPs
  - Banking / payment details
  - Tokens and secrets
- If the screen is locked:
  - Zero waits for fingerprint / unlock.
  - She announces once and resumes the exact step after unlock.
  - She never claims progress while locked.

### 5. Check correctness before proceeding

- **Adi's core rule:** understand the task, search/check whether the screen is correct, only then proceed.
- Recipient identity is fail-closed:
  - Intended recipient must match the screen recipient.
  - Chat title alone is not enough.
  - Conversation proof requires the correct title plus message field / conversation surface.
  - Profile/media pages are not chats.
  - Preview recipient, such as “1 selected recipient …”, must match the locked recipient.
  - Mismatch aborts in Hindi, revokes approval, and never claims sent/opened.
- App chooser is blocked state, never “done”.
- Permission choices are distinct:
  - “Precise” location is not “Allow”.
  - Permission is granted only when the user authorised it and the dialog actually closes.
- Counts and controls are targeted precisely:
  - Guest count plus/minus must change the verified count.
  - Cart or unrelated buttons are vetoed for count tasks.

### 6. Act once, then verify

- Zero performs one bounded action at a time.
- After every action, she re-observes the screen.
- Completion requires verified evidence:
  - Correct app foreground
  - Correct chat / recipient
  - Draft text present
  - Preview ready
  - Send field cleared / preview gone / receipt evidence
  - Camera lens settled
  - Page content actually loaded
- Dispatch is not done.
  - Firing an intent is not success.
  - Tapping a button is not success.
  - Planner belief is not success.
- Unknown outcome stays unknown:
  - Never claimed as sent.
  - Never auto-resent.
  - Reconciled by observation or user acknowledgement.

### 7. Speak only verified truth

- One narrator owns spoken status.
- Duplicate announcements are deduplicated.
- Internal retries are silent.
- At most one meaningful progress update on longer tasks.
- No repeated filler such as “ek second, ek second”.
- Internal reasoning / monologue never leaks into voice.
- Speech names the observed recipient/screen, not only the requested one.
- Hindi narration identity stays separate from draft language:
  - Zero can narrate in Hindi while drafting an English message for a recipient.

### 8. Handle correction, cancel, and retake

- “Nahi, Maulik kholo” means open the corrected chat — never open an app named “nahi”.
- Cancel is a hard interrupt:
  - Generation/epoch increments.
  - Queued speech and active audio stop.
  - Pending candidates and drafts are cleared.
  - Delayed callbacks become inert.
  - Already-dispatched actions are reconciled, not blindly repeated.
- Photo retake stays in camera/preview flow:
  - It never reopens an old WhatsApp chat.
  - Stale duplicate-candidate state is wiped.
- Loop breaker:
  - Same tap on an unchanged screen stops quickly.
  - Zero lists visible options or asks, instead of tapping forever.

### 9. Learn from the session

- History records voice, operator steps, timings, screen classification, and outcomes.
- Corrections become stored rules.
- Reflection rules capture what worked and what failed.
- Screen rules capture taught meanings for unknown screens.
- The next build is driven by real phone-session evidence, not assumptions.

---

## Current Capabilities

- **Voice and conversation**
  - Gemini Live voice session
  - Hindi-first companion talking style
  - Hindi / English / Hinglish understanding
  - Text chat with memory and personality
  - Floating companion character / overlay foundations
- **Phone operator**
  - Open apps by name
  - Home / back / scroll / tap visible labels / type drafts
  - Screen snapshot and screen explanation
  - Lock waiting and resume
  - Chooser detection
  - Stop / cancel controls
- **WhatsApp**
  - Open WhatsApp and chats
  - Search chats, duplicate candidate selection
  - Draft messages and stop before send
  - Explicit voice send confirmation
  - In-WhatsApp camera, front camera, photo capture, caption, preview
  - Latest gallery attach flow
  - Recipient identity gate before capture/send
  - Profile page veto — profile is not conversation
- **Chrome / web**
  - Open Chrome, new tab, search, open official sites
  - Read page content and answer from evidence
  - Barbeque Nation style booking exploration
  - Book a Table ranking over generic Reservation
  - Stop before booking confirmation / payment
  - Honest stop on security verification
- **Camera**
  - Open camera, front/rear switch, photo capture, video mode
  - Gallery/album intent handling
  - Honest verification when gallery does not open
- **Instagram**
  - Open Instagram
  - DM vs Home classification work
  - Reels navigation and profile double-tap account-switch work
- **Memory and learning**
  - Approved memories
  - Correction learning
  - Screen rules
  - Reflection rules
  - Editable SOUL / USER context foundations
- **History and proof**
  - Session-wise history
  - Copy/share session for debugging
  - Per-step timings and screen evidence

---

## Architecture

- **Mobile-only Android app**
  - Native Java Android codebase
  - WebView character layer with Three.js / VRM foundations
  - All core functionality runs on the phone
- **Voice layer**
  - Gemini Live for realtime voice
  - Android speech/TTS support paths
  - Hindi/Hinglish language policy
  - Deterministic transcript backup for clear phone commands
- **Operator layer**
  - Android AccessibilityService
  - Observe → check → act → verify loop
  - Screen classification and redacted snapshots
  - Bounded actions, loop breaker, cancel epoch
- **Coordinator layer**
  - One authoritative task state owner
  - Planner proposes, operator acts, verifier checks, narrator speaks
  - Step outcomes: verified / blocked / retryable / unknown / failed
  - Confirmation tokens bound to task, recipient, account, payload, and action
- **Safety layer**
  - Autonomy tiers
  - Recipient identity gate
  - Send-token expiry and atomic consume
  - Edit-revert revokes approval
  - Unknown-outcome quarantine
  - Hard stops for money/delete/sensitive/security flows
- **Vision direction**
  - Accessibility tree / intent layer is primary authority.
  - Pixel vision is a scoped fallback for opaque WebView surfaces only.
  - Pixel capture requires explicit revocable consent.
  - No pixel upload inside WhatsApp, banking, OTP, or sensitive flows.
  - Tree/vision conflict fails closed for identity and irreversible actions.
- **Storage**
  - Encrypted on-device storage for keys, memories, history, and rules
  - User-entered API key stays on device
  - No secrets in repository or documentation

---

## Development Workflow

- **Team model**
  - **Eva — brain / team leader:** assigns work, gathers reviews, judges true vs false, integrates.
  - **Astra — code specialist:** writes and develops code modules in the original project chat.
  - **Gemini — contradictor:** attacks decisions, finds negatives and edge cases.
  - Equal specialist employees, different strengths; final judgement stays evidence-based.
- **Build gate**
  - Written user-journey checklist before every Zero build delivery.
  - Simulate exactly what the user does on phone:
    - Fresh install / update in place
    - Paste current-format key
    - Voice “WhatsApp खोलो”
    - Voice current-info question with internet answer
    - Operator panel
    - WhatsApp draft stop-before-send
    - Correction learning
    - Safety refusal
    - Normal chat not hijacked
  - Each item checked at least twice by different methods.
  - Any failure means fix and re-run the whole checklist.
  - Anything unverifiable in VM is labelled **UNVERIFIED**, never claimed pass.
- **Phone-test loop**
  - Build Zero Test.
  - User tests on real phone.
  - History session is shared as evidence.
  - Wins and failures are separated honestly.
  - Root causes are judged against code.
  - True issues are fixed; false claims are dropped.
  - Next version is generated only after the user's test verdict.
- **Version discipline**
  - Original Zero stays untouched.
  - Zero Test updates in place.
  - No new app/package per version.
  - GitHub push only for phone-verified working versions, after approval.
  - Dashboard updates in the same turn as every build delivery.

---

## Honest Current State

- **What works well**
  - Hindi companion talking style
  - Opening WhatsApp, Camera, Instagram, Chrome
  - Front camera, photo capture, video mode
  - WhatsApp draft/send in verified happy paths
  - Screen snapshot answers in many surfaces
  - Honest stops for security checks and some unverified actions
- **What is still being fixed**
  - Screen understanding in complex surfaces
  - WhatsApp search/profile/conversation distinction
  - Permission dialogs and precise control targeting
  - Gallery/album navigation
  - Instagram Reels/account switching reliability
  - Booking flows with dynamic WebView controls
  - Duplicate speech, filler, and monologue suppression
  - Pixel-level grounding with proper consent
- **Important lesson already learned**
  - A previous test sent a photo to the wrong WhatsApp recipient because screen recipient evidence was ignored.
  - That failure changed the architecture: recipient identity is now fail-closed, mismatch aborts, and speech must follow verified screen truth.
  - Reliability and privacy come before new capabilities.

---

## Roadmap

- **Phase A — Reliability core**
  - Recipient identity gate everywhere
  - Verified outcome for every operator step
  - Single narrator, no duplicate/filler/monologue leaks
  - Hard cancel/retake with stale-state wipe
  - Loop breaker and bounded recovery
- **Phase B — Screen intelligence**
  - Stronger screen classification per app
  - WhatsApp, Chrome, Camera, Instagram playbooks
  - Permission/count/control targeting
  - Consent-gated pixel fallback for opaque WebView
  - Step-by-step visual verification
- **Phase C — Compound assistant tasks**
  - Multi-step WhatsApp, Chrome, booking, camera, gallery flows
  - Relationship/style-per-person drafting
  - Reply handling and task closing
  - Voice notes as Zero herself
- **Phase D — Learning and memory**
  - Correction accuracy
  - Screen-rule learning
  - Reflection and playbook improvement
  - Approved long-term memory with user control
- **Phase E — Emotion and presence**
  - Mood state, character expression, check-ins
  - Companion overlay polish
  - Personality consistency across voice/chat/tasks
- **Phase F — Friends beta**
  - Dummy-recipient soak tests
  - Multiple devices / OEM checks
  - Accessibility and policy review
  - Free vs paid decision after real usage
- **Phase G — Wake word and public readiness**
  - Optional wake word
  - Play Store accessibility-policy compliance
  - WhatsApp automation policy review
  - Privacy, consent, data deletion, and support readiness

---

## Future Expectations

- **Short term**
  - Zero should reliably open the correct chat, prove it, draft safely, and send only to the verified recipient.
  - Booking and web tasks should choose visible correct options, handle permission/count controls, and stop before payment.
  - Instagram, gallery, and camera flows should verify surface changes honestly.
- **Medium term**
  - One scrambled voice command should complete a compound phone task end to end.
  - Zero should explain what she sees, what she is doing, and what remains — without false claims.
  - Corrections should visibly improve the next attempt.
- **Long term**
  - A real hands-free personal assistant for the phone.
  - Humanlike Hindi/Hinglish companion with memory, emotion, judgement, and task execution.
  - Safe enough for friends/community beta, then a free/paid public decision.
  - Wake word and deeper autonomy only after reliability, privacy, and policy gates pass.

---

## Safety and Privacy Principles

- User authority is final.
- Personality never overrides safety.
- Unknown confidence stays unknown.
- Unverified functionality is never reported as working.
- Proposal, handoff, and completed action are distinct states.
- No silent migration of personal data.
- No screenshot upload without explicit consent design.
- No banking/payment/password/OTP automation.
- No CAPTCHA/security-check bypass.
- History and memories are user-controlled and deletable.
- Real-recipient testing follows dummy-recipient and fail-closed gates.

---

## Project Note

- Zero is not a one-day demo.
- It is a long-term product being built through real phone tests, failure evidence, contradiction reviews, and verified fixes.
- The goal is simple:
  - **Understand the task.**
  - **Check the screen.**
  - **Act carefully.**
  - **Verify truthfully.**
  - **Learn from mistakes.**
  - **Become a real personal assistant.**
