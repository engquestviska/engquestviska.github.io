// Pure rules, no page access, so scripts/student-logic.test.mjs can check them.

export const CHAPTERS = [1, 2, 3];
// The server stores the site's chapter 1 as '4', 2 as '5' and 3 as '6'.
export const serverChapter = (n) => String(n + 3);
export const PASS = 75;
const PARTS = ['Task 1', 'Task 2', 'Task 3', 'Formative', 'Summative'];

// Same curve as the server's levelFromXp: level N to N+1 needs 5 + 5N XP.
export function level(xp) {
  xp = Math.max(0, Number(xp) || 0);
  let n = 1, need = 10, floor = 0;
  while (xp >= floor + need) { floor += need; n++; need += 5; }
  return { level: n, into: xp - floor, need };
}

// A 0 in the grade book means "not handed in yet", so it is not shown as a score.
const realScore = (v) => (v === '' || v == null || Number(v) === 0 ? null : Number(v));

export function driveId(link) {
  const m = /\/d\/([A-Za-z0-9_-]+)/.exec(String(link || '')) || /[?&]id=([A-Za-z0-9_-]+)/.exec(String(link || ''));
  return m ? m[1] : '';
}
export function youtubeId(link) {
  const m = /(?:youtu\.be\/|[?&]v=|\/embed\/|\/shorts\/)([A-Za-z0-9_-]{6,})/.exec(String(link || ''));
  return m ? m[1] : '';
}
export const safeLink = (link) => (/^https?:\/\//i.test(String(link || '')) ? String(link) : '');

// Which file belongs to which task. A title that says "Task 2 ..." goes to task 2 and loses that
// prefix, because the screen already says it; the others fill the empty places in upload order.
export function placeFiles(files) {
  const slots = [null, null, null], rest = [];
  for (const f of files) {
    const m = /^\s*task\s*([1-3])\b[\s:.,-]*(.*)$/i.exec(f.title || '');
    if (m && !slots[m[1] - 1]) slots[m[1] - 1] = { ...f, title: m[2] || 'Instructions' };
    else rest.push(f);
  }
  const extra = rest.filter((f) => { const i = slots.indexOf(null); if (i < 0) return true; slots[i] = f; return false; });
  return { slots, extra };
}

// Everything a task screen needs, from the separate server answers.
export function buildChapters({ names = [], submissions = {}, ticks = {}, assignments = {}, chapterScores = {} }) {
  const items = submissions.items || [];
  const statuses = submissions.statuses || {};
  // A new upload replaces all older photos, so photos of one task were always sent together: if the
  // teacher judged any of them, the task is judged.
  const judged = (photos, words) => photos.some((p) => words.includes(p.status));
  return CHAPTERS.map((ch) => {
    const { slots, extra } = placeFiles(assignments[ch] || []);
    const marks = (chapterScores[ch] || {}).scores || {};
    const tasks = [1, 2, 3].map((n) => {
      const key = `C${ch}T${n}`;
      const photos = items.filter((i) => i.task === key);
      const raw = statuses[key];
      const score = realScore(marks['Task ' + n]);
      let status = 'todo';
      if (raw === 'rejected' || judged(photos, ['rejected'])) status = 'back';
      else if (raw === 'approved' || raw === 'reviewed' || judged(photos, ['approved', 'reviewed'])) status = 'done';
      else if (raw === 'pending') status = 'wait';
      // Work handed in on paper: the teacher ticked it or gave a score without any photo.
      else if (ticks[key] || score !== null) status = 'done';
      return { key, ch, n, status, score, photos, file: slots[n - 1] };
    });
    return { ch, name: names[ch - 1] || '', tasks, extra };
  });
}

// The one thing to do now: sent-back work first, then the earliest open task.
export function nextTask(chapters) {
  const all = chapters.flatMap((c) => c.tasks);
  return all.find((t) => t.status === 'back') || all.find((t) => t.status === 'todo' && t.file) || null;
}

// The chapter the class is working on: the last one with instructions or work in it.
export function currentChapter(chapters) {
  const next = nextTask(chapters);
  if (next) return next.ch;
  const used = chapters.filter((c) => c.tasks.some((t) => t.file || t.status !== 'todo'));
  return used.length ? used[used.length - 1].ch : 1;
}

export function taskCounts(chapters) {
  const open = chapters.flatMap((c) => c.tasks).filter((t) => t.file || t.status !== 'todo');
  return { total: open.length, sent: open.filter((t) => t.status === 'done' || t.status === 'wait').length };
}

export function attendance(classData, no) {
  const me = ((classData && classData.students) || []).find((s) => String(s.no) === String(no));
  const days = ((classData && classData.meetings) || []).map((m) => {
    const raw = String((me && me.attendance['m' + m.number]) || '').toLowerCase();
    const status = { present: 'Present', p: 'Present', absent: 'Absent', a: 'Absent', sick: 'Sick', s: 'Sick', permit: 'Permit', permission: 'Permit' }[raw] || '';
    return { date: m.date, status };
  }).filter((d) => d.status);
  const present = days.filter((d) => d.status === 'Present').length;
  return { days: days.reverse(), present, total: days.length, percent: days.length ? Math.round((present / days.length) * 100) : null };
}

// The server sends the rank itself once login is required; before that it sends the whole class.
export function finalScore(res, no) {
  const all = (res && res.students) || [];
  const me = all.find((s) => String(s.no) === String(no));
  if (!me) return null;
  const avg = (s) => (s.calc['Final Score'] === '' ? null : Number(s.calc.Average));
  const mine = avg(me);
  const ranked = all.filter((s) => avg(s) !== null);
  return {
    final: me.calc['Final Score'],
    exam: me.scores.ASAT,
    chapters: CHAPTERS.map((n) => me.calc['Chapter ' + n]),
    rank: res.rank !== undefined ? res.rank : mine === null ? null : 1 + ranked.filter((s) => avg(s) > mine).length,
    of: res.ranked !== undefined ? res.ranked : ranked.length,
  };
}

export const chapterParts = (mine) => PARTS.map((name) => ({ name, value: mine && mine.scores ? mine.scores[name] : '' }));

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
// Server stamps are Jakarta time, "2027-01-12 09:30" or "2027-01-12".
export function niceDate(stamp, now = new Date()) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(stamp || ''));
  if (!m) return '';
  const day = Date.UTC(+m[1], m[2] - 1, +m[3]);
  const jakarta = new Date(now.getTime() + 7 * 3600e3);
  const diff = Math.round((Date.UTC(jakarta.getUTCFullYear(), jakarta.getUTCMonth(), jakarta.getUTCDate()) - day) / 864e5);
  if (diff === 0) return 'Today';
  if (diff === 1) return 'Yesterday';
  return `${DAYS[new Date(day).getUTCDay()]}, ${+m[3]} ${MONTHS[m[2] - 1]}`;
}

export function classLabel(id) {
  const m = /^(XI|X)([A-Z])(\d+)$/.exec(String(id || ''));
  return m ? `${m[1]} ${m[2]}-${m[3]}` : String(id || '');
}
export const gradeOf = (id) => (/^XI/.test(String(id || '')) ? '11' : '10');

// "RAKA CONTOH" and "raka contoh" both read "Raka".
export function firstName(student) {
  const w = String(student.nickname || student.name || '').trim().split(/\s+/)[0] || 'there';
  return w.charAt(0).toUpperCase() + w.slice(1).toLowerCase();
}
