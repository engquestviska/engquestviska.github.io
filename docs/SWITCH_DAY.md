# Switch day: from the old EngQuest to the new one (Semester 2)

The owner says "go"; Claude does the steps in this order. About an hour, while students are not using EngQuest.
**Done on 2026-12-21** (steps 1 to 5 and 7), at the owner's request, because nobody used EngQuest in the holiday. The Semester 1 copy is a database file, `D:\EngQuest-Semester1\engquest-sem1.db`, not a Turso database. Still open: step 6, login slips, before the first lesson on 4 January 2027.

Ready since 2026-12-21: apps and version files are already on `revamp`, the rehearsal passed on that day's data, and an empty `student_accounts` table already exists in the live database (nothing uses it yet).

## Before the day

- [ ] The owner has tried the new student website, teacher website and both test apps, and is happy.
- [x] Apps stay as hidden-name files on the website, as now. GitHub Releases can wait for a later update (needs a download test on XL).
- [ ] Look at the waiting photos (13 on 2026-12-21). The rollover clears the list.
- [ ] Rehearsal on a copy of real data passes: `node migrate/rehearse-rollover.mjs` (server repo, branch `revamp`), right after a fresh backup.

## On the day

1. **Backup (reads only).** Server repo: `node migrate/backup-prod.mjs --prod --apply`. Keep the file.
2. **Semester 1 database.** Make a new empty Turso database `engquest-sem1`. Set `RESTORE_DB_URL` and `RESTORE_DB_TOKEN` to it, then `node migrate/restore-backup.mjs <the backup file> --apply`. Every table must say OK. Nothing uses this database; it is Semester 1, kept as it was.
3. **LIVE: new server.** Merge server `revamp` into `main`. Add the tables the new server needs, each dry run first, then `--apply`: `migrate/add-student-accounts.mjs --prod` and `migrate/add-semester-archive.mjs --prod`. Then `npx wrangler deploy`. The old website and apps keep working on it.
4. **LIVE: Semester 2.** `node migrate/rollover-semester.mjs --prod` (look), then the same with `--apply`. Keep the undo file next to the backup. Scores, XP, photos list, attendance and strikes start empty; words stay; Semester 1 lessons move into Learn's closed "Semester 1" section; Chronicle and My ASAS are off.
5. **LIVE: new website.** Merge site `revamp` into `main`, run `node scripts/check-site.mjs`, push (the owner's git hook may need the owner to push). Old addresses now open the new pages.
6. **Student logins.** Teacher website, Students: make the logins for each class and print the slips. The teacher hands them out in the first lesson. Only after every class has its slips, turn on "login required" (`student_auth_required = 1`).
7. **Apps.** Nothing extra: student app 3.0 and teacher app 5.0 go out with step 5, and phones show "Update" by themselves. Before step 5, set the 3.0 date in `app-version.json`, and rebuild an app if its code changed since 2026-12-21.
8. **Check on a phone and a laptop.** Log in as a student with a slip: Home, Tasks (send a photo), Scores at 0, Learn with the closed Semester 1 section, My words. Log in as the teacher: Check work shows the photo, approve it with a score, the student sees it. An old bookmark (`grade10/scores.html`) opens the new Scores.

## If something goes wrong

- Website: revert the merge on `main` and push; the old site comes back at once.
- Semester 2 data: `node migrate/rollover-semester.mjs --prod --undo <undo file>` (look), then `--apply`. Anything entered after the switch is lost, so decide fast.
- Server: `npx wrangler rollback` to the previous version.
- Worst case: the step 1 backup rebuilds the whole database (`docs/UNDO.md` in the server repo).
