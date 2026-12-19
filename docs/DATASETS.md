# Zero-AI datasets — slang / Hinglish / emotion / intent

Date: 2026-12-20 (IST). Free only, no accounts, no payments. App source in
`~/workspace/zero-recovered/zero-android` was **not** modified.
All work is in `~/workspace/zero-recovered/datasets/`.

## Deliverables

| File | Size | Contents |
|---|---|---|
| `zero-lexicon.json` | 36 KB (< 150 KB target) | version 1.0.0; slang 87, hinglishPhrases 50 (137 slang/phrase total), emotionCues 52, intentExamples 66, styleExamples 18 |
| `heldout-examples.json` | 6.2 KB | 30 test examples, verified zero exact-text overlap with the lexicon |
| `build_lexicon.py` | 24 KB | Reproducible generator; lexicon entries are original hand-distilled paraphrases |
| `samples/` | 204 KB total | Small rows-API samples + API/license metadata (see below) |

Intent coverage (66): open_app 8, message_contact 8, emotion_support 8,
call_contact 7, reminder 6, note 6, search 6, correction 6, greeting 6,
meeting_plan 5. Emotion cues (52) span 20 labels aligned to the GoEmotions
label set (joy, sadness, anger, fear, surprise, love, gratitude, excitement,
disappointment, annoyance, nervousness, relief, pride, embarrassment,
confusion, caring, optimism, admiration, remorse, neutral), intensity 1–3.
Script: mostly Hinglish Roman, plus 8 Devanagari slang entries.

Schema (`zero-lexicon.json`):
`{version, slang:[{term,meaning,normalized,lang}],
hinglishPhrases:[{phrase,meaning,intent}],
emotionCues:[{cue,emotion,intensity}],
intentExamples:[{text,intent,slots}],
styleExamples:[{context,reply,style}]}`

Held-out schema: `{version, examples:[{text, expectedIntent,
expectedEmotion, normalizedMeaning}]}` — scrambled commands, slang and
emotion texts **not** present in the lexicon, for accuracy tests.

## Sources used (license verified on official card/API, 2026-12-20)

Verification method: Hugging Face dataset card search results **plus**
`https://huggingface.co/api/datasets/<id>` `cardData.license` / `license:`
tags, fetched directly. Only permissive licenses (MIT / Apache-2.0 /
CC-BY / CC0) were accepted.

| Dataset | Source URL | License (verified) | Full size | What was sampled |
|---|---|---|---|---|
| PHINC — Parallel Hinglish Social Media Code-Mixed Corpus (LingoIITGN) | https://huggingface.co/datasets/LingoIITGN/PHINC | CC-BY-4.0 (`cardData.license: cc-by-4.0`) | 13,738 Hinglish–English pairs | Rows API: 30 rows @ offset 0 + 30 @ offset 1000 (`samples/phinc_sample*.json`, ~15 KB) |
| COMI-LINGUA (LingoIITGN, IIT Gandhinagar) | https://huggingface.co/datasets/LingoIITGN/COMI-LINGUA | CC-BY-4.0 (`cardData.license: cc-by-4.0`) | 125K+ instances, 5 tasks, Roman + Devanagari | Rows API: 30 rows, MT config (`samples/comi_lingua_mt_sample.json`, 81 KB). Note: MT sample rows were largely formal/news Hindi — useful for script/translation patterns, weak for slang; slang entries were therefore hand-distilled, not copied. |
| GoEmotions (Google Research) | https://huggingface.co/datasets/google-research-datasets/go_emotions | Apache-2.0 (`cardData.license: ['apache-2.0']`; card: GitHub repo Apache License 2.0) | 58k Reddit comments, 27 emotions + neutral | Rows API: 30 + 30 rows, simplified/train (`samples/goemotions_sample*.json`, ~10 KB). Used for the emotion label taxonomy; cues themselves are original Hinglish paraphrases. |
| CLINC150 / clinc_oos (Clinc) | https://huggingface.co/datasets/clinc/clinc_oos | CC-BY-3.0 (`cardData.license: ['cc-by-3.0']`) | 150 intents + out-of-scope, 10K–100K rows | Rows API: 30 + 30 rows, plus/train (`samples/clinc_sample*.json`, ~12 KB). Used for assistant-intent taxonomy (make_call, text, reminder, schedule_meeting, greeting, …); Zero's 10 intents are a phone-assistant subset/remap. |
| MASSIVE (Amazon Science) | https://huggingface.co/datasets/AmazonScience/massive | CC-BY-4.0 (`cardData.license: ['cc-by-4.0']`; LICENSE file fetched, head in `samples/massive_LICENSE.txt`) | >1M utterances, 52 languages incl. hi-IN, 60 intents, 55 slots | **No rows sampled**: it is a script dataset (`massive.py`), datasets-server rows API returned 501/404, and the full tarball is far larger than the few-MB budget. Only README/LICENSE heads (~16 KB) fetched. Used as taxonomy reference only (virtual-assistant intents/slots, Hindi locale exists). |

Total downloaded: ~204 KB in `samples/` — well under the few-MB cap.
No raw large data is bundled in the lexicon.

Attribution (CC-BY / Apache-2.0): PHINC & COMI-LINGUA — Lingo Research
Group, IIT Gandhinagar; GoEmotions — Demszky et al. 2020, Google Research;
CLINC150 — Larson et al. 2019, Clinc; MASSIVE — Amazon Science
(FitzGerald et al. 2022). Keep this file (or an equivalent NOTICE) with any
shipped asset derived from these sources.

## Rejected, and why

| Dataset | Reason |
|---|---|
| dair-ai/emotion — https://huggingface.co/datasets/dair-ai/emotion | License `other`; card states "The dataset should be used for educational and research purposes only." Not permissive → **rejected, no rows downloaded** (only API metadata kept as evidence). GoEmotions covers the same need under Apache-2.0. |
| IndieMH (Hinglish mental-health) | CC-BY-NC-4.0, gated, non-commercial research only → rejected. |
| Bobble Hinglish Sports Dataset (BHSD) | CC-BY-NC-ND-4.0 → rejected (NC + ND). |
| LinCE code-switching benchmark | Mixed/unclear per-corpus licenses (some subsets unspecified) → not used; PHINC + COMI-LINGUA cover Hinglish under clear CC-BY-4.0. |
| MASSIVE full tarball | License is fine (CC-BY-4.0) but size/script format breaks the small-sample rule → taxonomy only, see above. |

## Sampled vs hand-distilled — honesty

- **Sampled:** the rows in `samples/` (180 rows total across PHINC,
  COMI-LINGUA MT, GoEmotions, CLINC) plus license/API metadata. These were
  read to ground taxonomy, label names, code-mixing patterns and intent
  shapes.
- **Hand-distilled / original:** every entry in `zero-lexicon.json` and
  `heldout-examples.json` was written for Zero (Indian phone-assistant
  context: scrambled commands like "ajay ko message kar meeting plan",
  slang normalization, per-person reply styles). They are paraphrases and
  new examples, **not bulk copies** of dataset rows — which also keeps the
  asset at 36 KB and avoids shipping Reddit/Twitter text in the APK.
- **This is not model training.** A 273-entry lexicon does not teach a
  model Hinglish the way fine-tuning would. It is a retrieval/prompt aid:
  it helps an LLM (or a small on-device matcher) normalize slang, pick an
  intent, read emotion cues, and match reply style. Expect it to help most
  on common commands and clear emotion cues, and to miss rare slang,
  sarcasm, heavy dialect (Bhojpuri/Telugu code-mixing is barely covered),
  and ambiguous words — e.g. `kal`/`parso` (tomorrow/yesterday) and
  `accha`/`free hai kya` are flagged as context-decided in the lexicon
  itself rather than falsely resolved.

## How the lexicon will be used (RAG-style retrieval into prompts)

1. Ship `zero-lexicon.json` (36 KB) as an Android asset — negligible APK cost.
2. On each user utterance: cheap on-device matching first (substring /
   token-overlap / normalized edit distance over slang terms, phrases,
   emotion cues, intent examples). No embeddings model needed at this size;
   a simple inverted index over ~273 entries is instant.
3. Inject only the top-k (e.g. 5–10) matched entries into the LLM prompt as
   grounding: normalized meaning, candidate intent + slots, emotion cue +
   intensity, and the style example matching the contact type
   (mother = hindi_respectful, close friend = hinglish_informal,
   manager/client = english_formal, …).
4. The LLM still makes the final call (intent, slots, reply, confirm-before-
   send for commitments) — the lexicon constrains and informs, it does not
   auto-execute. Scrambled word order is handled by matching intent
   examples by content words, not word sequence.
5. Evaluate with `heldout-examples.json`: run the 30 held-out texts through
   the same retrieval + prompt path and score intent/emotion/normalized
   meaning. Add failures as new lexicon entries (and write fresh held-out
   examples so the test stays honest); bump `version`.

## Limits / next steps

- Coverage is Hindi/English/Hinglish only; Telugu/Bhojpuri slang is a gap
  worth a v1.1 pass if Aditya wants it.
- Emotion intensity is a rough 1–3 hand scale, not a calibrated score.
- Style examples (18) cover common relationships; per-contact learned
  style from real chat history should override these defaults over time.
- If Zero later fine-tunes a small on-device model, PHINC/COMI-LINGUA
  (CC-BY-4.0), GoEmotions (Apache-2.0), CLINC150 (CC-BY-3.0) and MASSIVE
  hi-IN (CC-BY-4.0) are the license-clean training candidates — with
  attribution retained.
