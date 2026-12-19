# Zero — Architecture Decisions

## ADR-001: Continue from recovered v0.5 source (2026-12-20)
Aditya recovered the Zero source (originally built with a ChatGPT model he calls Astra) and shared two zips: `Zero-Android-Source` (v0.5.0, versionCode 6) and a PC-readiness evidence/backup bundle. The APK on his phone is v0.4.1; the source is newer (language-policy/personality/emotion-intensity foundations). Decision: treat `zero-android/` v0.5 source as the codebase of record, extracted at `~/workspace/zero-recovered/zero-android/`. Do not rewrite from scratch; evolve toward ZERO_VISION_SPEC.md pillars. No code is untouchable (Aditya, 2026-12-20), but working behaviour is preserved unless a change is deliberate.

## ADR-002: Build order toward the vision
1. Operator layer (accessibility-based app control, per-app skills) — biggest gap.
2. Relationship/style memory per person + correction-learning loop.
3. Voice-note/call plumbing (she presents as herself; text stays first-person as user).
4. Persistent emotion state + richer expression.
Wake word last; v1 remains switch/talking mode.

## ADR-003: Operator Layer v1 + autonomy tiers (2026-12-20, v0.6.0-test)
AccessibilityService operator (open app, tap visible text, type draft, scroll, home/back, snapshot) with hard stops: banking/payment/wallet/authenticator packages, password/OTP/payment screens, sensitive tap labels (Pay/Delete/Confirm payment...). Autonomy: minor navigation/drafting alone; sending/commitments confirm with exact preview; money/delete/sensitive always stop. WhatsApp flow types the draft and stops before Send; send only after Aditya's explicit confirm, verified WhatsApp in foreground. Every action logged (encrypted Vault, 60 entries), cancellable via Stop. Screen text is untrusted data, capped, password fields never read/typed.

## ADR-004: Jev-style typed decision layer, local first (2026-12-20)
Eva's call: Jev (TypeSafe System One) is a hosted API needing a key Aditya doesn't have and paid usage, which conflicts with earn-first/free-only for now. DecisionEngine mirrors Jev's typed interface locally: Choice/Score/Noul + confidence, used for autonomy gating, Hinglish intent routing, emotion scoring, sensitivity checks. Confidence thresholds: >=0.75 may act alone (minor only), below that ask. DecisionProvider is the seam: a hosted Jev provider can plug in later without changing callers. No signup, no spend.

## ADR-005: Correction learning + lexicon RAG (2026-12-20)
Corrections ("no, not like that: ...", Memory tab teaching) stored locally (max 40), inspectable/deletable, injected into chat/agent/live prompts; they never override safety stops or approval gates. Slang/Hinglish/emotion/intent lexicon distilled from open-licensed samples (PHINC + COMI-LINGUA CC-BY-4.0, GoEmotions Apache-2.0, CLINC150 CC-BY-3.0, MASSIVE CC-BY-4.0 taxonomy) into a 36KB on-device asset; top-k token-overlap retrieval into prompts. This is prompt grounding, not model training. See datasets/DATASETS.md.

## ADR-006: Side-by-side test identity (2026-12-20)
Original signing keystore is not in the recovered materials and the new test cert fingerprint differs from 0.4.1, so 0.6.0-test uses applicationId dev.zero.companion.test / label "Zero Test" and installs beside the working Zero without touching her data. Revisit when original keystore custody is confirmed.

## ADR-007: Private GitHub repo (2026-12-20, pushed)
Aditya approved a NEW PRIVATE repo `zero-ai-companion` under AdityaRaj2434 (https://github.com/AdityaRaj2434/zero-ai-companion) to keep GitHub consistent with the last working version and count toward his contribution streak. Code+docs push via snapshot; binaries (VRM, jars) stay in local backup, documented in BINARIES.md with SHA-256 hashes. Repo created in browser (App cannot create repos); App access = all repositories. Pushed 2026-12-20: initial commit 405b0ac (provider-generated empty README), BINARIES.md db493d0, v0.5.0 baseline 86e506e271c1fb13b22e2e3a9c99edf602a46239 (81 files), 0.6.0-test 028acf7b7348dc33416a79dceb4fd9f365673c15 (98 files incl. docs/BUILD_LOG_0.6.md, docs/DATASETS.md). Caveat: the App lacks the `workflows` permission — any snapshot containing `.github/workflows/*` fails tree creation with 403 (verified); the workflow is committed at docs/ci/android.yml with a note to move it via web UI/local clone to enable CI. Sync record: ~/workspace/zero-recovered/repo-export.muse-github-snapshot-sync.json. Aditya still to tick "Include private contributions on my profile" for the public streak squares.

## ADR-008: Gemini key format — allow new dotted keys (2026-12-20, v0.6.1-test)
Aditya's new AI Studio key was rejected with "That does not look like a Gemini API key." Root cause: MainActivity validation regex `[A-Za-z0-9_-]+` rejected '.', which Google's new-format keys contain (AQ.Ab... style); legacy AIza keys have no dot. Fix: extracted ApiKeyValidator — normalize() trims pasted whitespace/newlines, isAcceptable() allows `[A-Za-z0-9._-]+`, length 20-200, empty = clear key. Invalid chars (spaces inside, slash, quotes) still rejected. Covered by tests/ApiKeyValidatorTest.java (fake keys only). Version bumped 0.6.1-test / versionCode 8, same .test package and test signing key so it installs over Zero Test preserving data.
