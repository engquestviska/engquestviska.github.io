# My ASAS — design

Date: 2026-12-01 · Owner-approved choices marked **(owner)**; my calls marked *(call)*.

## Why

Grade 10 students got their ASAS English Totals in EngQuest and are already asking the teacher why they lost points. My ASAS lets each student see, on their own, which PG numbers they got wrong and exactly where each Uraian point went, with the reason in Indonesian. Mostly Uraian, because it is the complicated part **(owner)**.

## Goals

- One page per student: Total /100, PG /40, Uraian /60 (same numbers as EngQuest ASAT).
- PG: 40 boxes; wrong ones show the student's letter and the right letter. Later, one short Indonesian explanation per question (needs the PG question paper).
- Uraian: every part 41a–45b shows its score, then one line per item of the answer key's points guide with ✓/✗ and points; the reason sits **on the ✗ line** **(owner)**; model answer in English underneath.
- Opens **as soon as it is ready**, with its own switch, not tied to Chronicle **(owner)**.
- **No PIN** — "ASAS is not that serious" **(owner)**. Student opens it with the usual name/profile.

## Non-goals

- No question text (students have the paper).
- No quoting the student's own written words (option B, declined — too costly) **(owner)**.
- Grade 11 (no ASAS data). No share card. No teacher editing in the app.

## Anti-goals

- Numbers on the page that differ from EngQuest ASAT.
- Any page request returning another student's result.
- English-only reasons students can't read.

## Approach — chosen: results in the EngQuest database **(owner)**

Considered:
1. **Database + server request (chosen).** Upload each student's result to a new prod table; Worker action returns one student's result. Nothing about others reaches the page; fixes need no website release. Cost: a Worker deploy.
2. Per-class JSON files on the website. No server change, but all names/answers/scores would sit public in the GitHub repo history forever; fixes need a release. Rejected.
3. Native app screen. Rejected: owner chose one shared web page shown in the app (Chronicle pattern).

## Data

Sources (laptop, `C:\Users\acer\Downloads\Practice\`):
- PG: `Hasil_10_BING_ASAS2026.xlsx` — row 2 = key (cols I..AV, Q1–40), then one row per student (class, name, 40 letters, nilai).
- Uraian: `ASAS XE1-5/uraian_xe<N>_parts.csv` (scores after graceful rule) + `before_graceful/uraian_xe<N>_parts.csv` (to know which parts got the +1) + `uraian_xe<N>_log.csv`.
- Points guide: `C:\Users\acer\Downloads\SOAL_URAIAN_DAN_KUNCI_ASAS_BAHASA_INGGRIS_X.docx`.

Prod table *(call)*: `asas_results(student_id INTEGER PRIMARY KEY, data TEXT NOT NULL, updated_at TEXT)` where `data` is JSON:
```
{ pg: { score, answers: "CEDDB…" (40), key: "CEADB…" },
  uraian: { score, parts: [ { part:"44c", score:2, max:4, blank:false, appreciation:false,
            items:[ {label:"Perasaan dari catatan", pts:2, max:2},
                    {label:"Past tense (felt)", pts:0, max:1, why:"belum ada kata kerja; pakai \"felt\""} ],
            model:"In the end, Dina felt tired but happy." } ] },
  total }
```
- Match students to prod by name (difflib), as with the Totals (XE4 exam numbers are shifted).
- Upload checks: total == PG + Uraian == prod ASAT for every student; any mismatch stops the upload.
- No result (Laili XE4, Priscilla XE2, Putra XE5): no row → page says "Belum ada hasil ASAS untukmu."
- PG explanations later: setting `asas_pg_notes` (JSON, 40 entries) — page shows them when present.

## Uraian breakdown

- Item labels come from the points guide per part (e.g. 44c: feeling 2, past tense 1, full sentence 1).
- Every distinct teacher reason (~300) maps once to item points + an inline Indonesian `why` for each ✗ item (script asserts every reason is mapped and item points sum to the pre-graceful part score). Mapping lives next to `student_reasons.py`.
- Full marks: ticks only, "Benar!".
- Graceful parts (0 → 1): items shown ✗ as earned (0), plus a line "+1 apresiasi karena sudah mencoba menjawab".
- Blank ("not answered"): "Tidak dijawab" + model answer.
- Wrong-letter credit cases keep their note ("Jawaban ini kamu tulis di bagian …").

## Server (Engquest-turso-lab, `pilot/compat.mjs`)

- Student action `getMyAsas(classId, studentNo)` → `{open:false}` until setting `asas_open = 1`; then `{open:true, result}` or `{open:true, result:null}`. Returns only that student's row. Grade 11 → `{open:false}`.
- Migration script `migrate/add-asas-results.mjs` (create table); upload script `migrate/upload-asas.mjs` (dry run by default, `--apply`, backup not needed — new table).
- Tests in `pilot/test/` like the chronicle ones.

## Website (this repo)

- New page `asas.html` + `shared/js/asas-page.js` + `shared/css/asas.css` *(call: Clean + Friendly student look, blue G10 — a records page, not the Chronicle paper look)*.
- Shows "For <name> · class · No." + "Not you? Change name" like Chronicle.
- Home card on `grade10/index.html` via a small `shared/js/asas-card.js`, placed below the Chronicle banner; shown only when `getMyAsas` says open.
- Page order: header totals → Uraian (first, since that's what students ask about) *(call)* → PG grid.

## App (native-student)

- App 2.5: Home card under `ChronicleBanner` in `HomeScreen.kt`, opens the same page in the WebView (like "chronicle"). Short update note. Website goes live first; app follows.

## Rollout

1. Build breakdown mapping; owner reviews **5 real students** rendered on the page before anything goes live (Chronicle lesson: confirm how it looks).
2. Upload to prod, deploy Worker, push website, set `asas_open = 1`.
3. App 2.5 release.
4. PG explanations once the owner uploads the PG question paper.

## Left to the builder

Exact CSS, item label wording per part, how the WebView page is wired in the app (copy the chronicle route).
