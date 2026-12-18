# Switch day: from the old EngQuest to the new one (Semester 2)

The owner says "go"; Claude does the steps in this order. About an hour, while students are not using EngQuest.
Nothing here has been done yet. Every step that changes the live site is marked **LIVE**.

## Before the day

- [ ] The owner has tried the new student website, teacher website and both test apps, and is happy.
- [ ] XL test: a small test file in a GitHub Release downloads on a phone using XL data. If XL blocks it, the apps stay as hidden-name files on the website instead of Releases (step 7).
- [ ] Rehearsal on a copy of real data passes: `node migrate/rehearse-rollover.mjs` (server repo, branch `revamp`), right after a fresh backup.

## On the day

1. **Backup (reads only).** Server repo: `node migrate/backup-prod.mjs --prod --apply`. Keep the file.
2. **Semester 1 database.** Make a new empty Turso database `engquest-sem1`. Set `RESTORE_DB_URL` and `RESTORE_DB_TOKEN` to it, then `node migrate/restore-backup.mjs <the backup file> --apply`. Every table must say OK. Nothing uses this database; it is Semester 1, kept as it was.
3. **LIVE: new server.** Merge server `revamp` into `main`. Add the tables the new server needs, each dry run first, then `--apply`: `migrate/add-student-accounts.mjs --prod` and `migrate/add-semester-archive.mjs --prod`. Then `npx wrangler deploy`. The old website and apps keep working on it.
4. **LIVE: Semester 2.** `node migrate/rollover-semester.mjs --prod` (look), then the same with `--apply`. Keep the undo file next to the backup. Scores, XP, photos list, attendance and strikes start empty; words stay; Semester 1 lessons move into Learn's closed "Semester 1" section; Chronicle and My ASAS are off.
5. **LIVE: new website.** Merge site `revamp` into `main`, run `node scripts/check-site.mjs`, push (the owner's git hook may need the owner to push). Old addresses now open the new pages.
6. **Student logins.** Teacher website, Students: make the logins for each class and print the slips. Only then turn on "login required" (`student_auth_required = 1`), so no student is locked out before they have a slip.
7. **LIVE: apps.** Make GitHub Releases for student app 3.0 and teacher app 5.0 (signed files in `D:\android-dev\semester2-ready`, rebuilt from `revamp` if anything changed since). Set `apk` in `app-version.json` and `teacher-app-version.json` to the Release links, bump the version numbers, add the update notes, delete the two old APK files from the site, push. Phones show "Update" by themselves.
8. **Check on a phone and a laptop.** Log in as a student with a slip: Home, Tasks (send a photo), Scores at 0, Learn with the closed Semester 1 section, My words. Log in as the teacher: Check work shows the photo, approve it with a score, the student sees it. An old bookmark (`grade10/scores.html`) opens the new Scores.

## If something goes wrong

- Website: revert the merge on `main` and push; the old site comes back at once.
- Semester 2 data: `node migrate/rollover-semester.mjs --prod --undo <undo file>` (look), then `--apply`. Anything entered after the switch is lost, so decide fast.
- Server: `npx wrangler rollback` to the previous version.
- Worst case: the step 1 backup rebuilds the whole database (`docs/UNDO.md` in the server repo).
