# Daily Quest: short design

**Why:** the owner's last idea for EngQuest. The name promises a quest, so the student app gets one a day: a small game that gives points when it is finished. It must run for the whole of Semester 2 with no teacher work and no AI.

**Decided by the owner:** a game or quiz; in the student app only, not on the website; finishing it gives points; the games are mixed.

**Approaches:** one game every day (simplest, gets boring), all three games in one quest (too long for every day), or **a different game each day (picked)**.

**How it works**
- Mon/Thu match 5 pairs, Tue/Fri build 3 sentences, Wed/Sat monster battle (5 questions, 3 lives), Sun boss (10 questions, 4 lives).
- 10 points, Sunday 20, once a day. A lost battle can be tried again until midnight WIB. Missing a day loses nothing.
- Everyone in a grade gets the same quest; the phone shuffles the answers. A missed question comes back later in the same battle.
- Battles ask about that week's words, so the games practise the same words.
- 25 weeks of content per grade (4 Jan to 27 Jun 2027), then it starts again from week 1.

**Calls made while building**
- Questions live on the server (`Engquest-turso-lab/pilot/quest/`), so a wrong one can be fixed without an app update.
- Points are rows in `xp_awards` with the reason "Daily Quest": no database change is needed. One SQL statement does the once-a-day check and the insert.
- No bell entry or notification for the daily points; only a new level is told.
- The server cannot prove a student really played, because the phone reports the finish. Accepted: it is capped at once a day and does not touch grades.
- Without internet the win stays on the screen with "Try again"; nobody has to replay.

**Not included:** streaks, reminders, a teacher screen, the website.
