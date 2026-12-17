# EngQuest remake: design

Owner picked **Look B (Mac / iPhone style)** on 2026-12-17 from `docs/revamp-plan/index.html`. That page is the plan they reviewed; this file records it for builders.

## Why
The owner and the students are confused by the current site ("login or confirm profile? i myself am confused"). It looks made by a beginner. Wanted: a site that looks real, that a student understands without help, and that is quick.

## Goals
- A student opens it and sees the one thing to do next.
- 13 pages per grade become 5 screens: Home, Tasks, Scores, Learn, Me.
- One way in: username and password, once per phone.
- One set of pages for both grades. Grade 10 is blue, Grade 11 is teal.
- Short, easy English everywhere. No Indonesian in the interface.

## Not doing
- No Chronicle at the start of Semester 2. Semester 1 data and Chronicle stay untouched.
- No Student List for students.
- Nothing goes live until the owner says yes. All work stays on the `revamp` branches (site repo and server repo).

## Approaches considered
- **A Friendly:** colour header, yellow button, closest to the student app.
- **B Clean, chosen:** grey page, white grouped lists, sheets that slide up, colour only where you tap. "I want a style like Mac or iPhone."
- **C Bold:** big type on paper, closest to the Chronicle.

## Look rules
- Reading this as: a school tool for teenagers on phones, in an iPhone-settings style, dial ENERGY 1 / RHYTHM 2 / MOTION 1.
- Font: the phone's own system font on Apple devices, Figtree elsewhere. One family only.
- Page grey `#f2f2f7`, white groups with 16px corners, buttons 12px, no shadows except sheets.
- Colour marks actions and the current tab. Green, amber and red only mark a real status.
- Phone: tab bar at the bottom. Laptop: sidebar on the left like a Mac app.
- Blur only on the tab bar and the small top bar.

## Builder's calls
- `student/` is one page with five screens, plain JavaScript modules, no build step.
- Data is saved on the phone, so the next visit opens at once and then refreshes.
- Home loads everything in one `batch` request; the server's batch list was widened for that.
- Localhost never talks to the real server: `scripts/dev-revamp.mjs` runs the real server code on a throwaway in-memory database with pretend students.
- A task is the "next" one when it was sent back, or when its instructions are up and nothing was sent. Students can still send any task, because some instructions are given on paper.

## Steps
1. Student website. 2. Teacher website. 3. Student app. 4. Teacher app. 5. Go live: backup, rollover, login required, old pages redirect to the new ones.

Teacher app 5.0 notes: it needs the `revamp` server first (it approves work with `checkTask`). Its Chronicle screen and PIN reset are gone; "A student forgot their password" on Home replaces them. Without `app/google-services.json` it builds, but has no notifications, so a release build needs that file.
