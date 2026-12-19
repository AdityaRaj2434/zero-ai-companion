# Zero — Security Audit (recovered source, 2026-12-20)

Scope: static review of recovered v0.5.0 source zip + v0.4.1 APK. Not a full 30-point production audit; honest status per item group.

| Area | Status | Notes |
|---|---|---|
| Hardcoded secrets | PASS (static scan) | No API-key/private-key patterns in source text or APK assets. Gemini key is user-entered, encrypted on-device (Vault). 0.6.1: key shape check (ApiKeyValidator) allows dotted new-format keys, trims paste whitespace, rejects other chars; key never logged. |
| Cleartext traffic | PASS | `usesCleartextTraffic=false`; Gemini over HTTPS/WSS. |
| Backup exposure | PASS | `allowBackup=false`, `fullBackupContent=false`. |
| Exported components | PASS | Only MainActivity exported (launcher); service/receiver/evidence activity not exported. |
| Permissions | PASS (current) | Minimal set; no accessibility/contacts/call/SMS yet. Each new operator-layer permission needs its own review + disclosure. |
| Approval gates | PASS (current) | Writes/handoffs require exact approval; autonomy tiers from vision spec not yet implemented — design before loosening. |
| Prompt-injection handling | PARTIAL | Memories/notes/web treated as untrusted data in prompts; keep this when adding message-history access. |
| Public release readiness | N/A yet | BYO-key, no backend; Play policy review needed before any public release, especially accessibility automation. |
| Signing/keystore | UNKNOWN | APK signed ZERODEV; keystore location/ownership to confirm with Aditya before release builds. |

External Infrastructure Actions (Aditya's): confirm signing keystore custody; Gemini API billing/quota settings remain his.

## v0.6.0-test operator update (2026-12-20)
| Area | Status | Notes |
|---|---|---|
| Accessibility service | REVIEWED | Exported only with BIND_ACCESSIBILITY_SERVICE (system binds); user must enable in Android Settings; description discloses behaviour; canRetrieveWindowContent + gestures, no screenshot capability requested. |
| Operator hard stops | PASS (unit+sim) | Blocked packages (bank/paytm/phonepe/gpay/wallet/authenticator/password managers), blocked screen phrases (password/OTP/PIN/CVV), sensitive tap labels, password fields never read or typed, snapshot caps 80 labels/120 chars. |
| Send gate | PASS (unit+sim+UI) | Draft typing is minor; operator_send is confirm-tier, exact preview, WhatsApp-foreground verification before tapping Send. Tap "Send" via tap_text is reclassified confirm. |
| Screen-data injection | PARTIAL | Snapshot labels marked untrusted in agent prompt; model cannot add tools; autonomy policy is code, not prompt. Residual: a malicious screen could still mislead the planner into minor navigation — bounded, logged, cancellable. |
| Corrections/lexicon | PASS | Local only, deletable, capped; prompt injection via corrections bounded by "never override safety" + code-level policy. Lexicon is original distilled text from CC-BY/Apache sources, attribution in DATASETS.md. |
| Signing | CHANGED | New test keystore (toolchain/zero-test.keystore, dev password per build script default — treat as personal dev material, back up privately). Cert differs from 0.4.1; side-by-side .test identity prevents data wipe. |
| Play policy | N/A yet | Accessibility automation + WhatsApp operation would need policy review/declaration before any Play release; personal sideload test only. |
