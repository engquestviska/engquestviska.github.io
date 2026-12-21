// Pure rules for the teacher site, checked by scripts/teach-logic.test.mjs.

export const CLASSES = ['XE1', 'XE2', 'XE3', 'XE4', 'XE5', 'XIF7', 'XIF8', 'XIF9'];
export const COLUMNS = ['Task 1', 'Task 2', 'Task 3', 'Formative', 'Summative'];
export const STATUSES = ['Present', 'Sick', 'Permit', 'Absent'];

// The server lists one line per photo. The teacher judges a task, so photos of one task become one item.
export function groupWork(submissions) {
  const map = new Map();
  for (const s of submissions) {
    const m = /^C([1-3])T([1-3])$/.exec(s.task);
    if (!m) continue;
    const id = `${s.className}|${s.studentNo}|${s.task}`;
    const g = map.get(id) || { id, className: s.className, studentNo: s.studentNo, name: s.studentName, task: s.task, ch: +m[1], n: +m[2], photos: [], words: [], sentAt: '' };
    g.photos.push(Number(s.subId));
    g.words.push(s.status);
    if (s.timestamp > g.sentAt) g.sentAt = s.timestamp;
    map.set(id, g);
  }
  return [...map.values()].map(({ words, ...g }) => ({
    ...g,
    photos: g.photos.sort((a, b) => a - b),
    // Photos of one task are sent together, so one judged photo means the task was judged.
    status: words.includes('rejected') ? 'back' : words.includes('reviewed') || words.includes('approved') ? 'done' : 'wait',
  }));
}
// Waiting work: oldest first, so nobody waits too long. Checked work: newest first.
export function listWork(items, tab, className) {
  const mine = items.filter((g) => (tab === 'wait') === (g.status === 'wait') && (!className || g.className === className));
  const dir = tab === 'wait' ? 1 : -1;
  return mine.sort((a, b) => dir * (a.sentAt < b.sentAt ? -1 : a.sentAt > b.sentAt ? 1 : a.photos[0] - b.photos[0]));
}

// A typed score: '' stays empty, "85,5" is 85.5, anything outside 0 to 100 is null.
export function readScore(text) {
  const t = String(text).trim().replace(',', '.');
  if (t === '') return '';
  const n = Number(t);
  return Number.isFinite(n) && n >= 0 && n <= 100 ? n : null;
}

// Cells copied from Excel or Sheets: lines, then tabs. One line at the end is only the copy's line break.
export function readPaste(text) {
  const lines = String(text).replace(/\r/g, '').split('\n');
  if (lines.length > 1 && lines[lines.length - 1] === '') lines.pop();
  return lines.map((l) => l.split('\t'));
}
// Where pasted cells land, starting at one box. Cells outside the table are dropped and counted.
export function placePaste(cells, row, col, rows, cols) {
  const out = []; let outside = 0, bad = 0;
  cells.forEach((line, r) => line.forEach((text, c) => {
    if (row + r >= rows || col + c >= cols) { outside++; return; }
    const value = readScore(text);
    if (value === null) { bad++; return; }
    out.push({ row: row + r, col: col + c, value });
  }));
  return { cells: out, outside, bad };
}

// The same chapter score the server counts: tasks 20%, Formative 30%, Summative 50%, empty parts are 0.
export function chapterScore(scores) {
  const v = COLUMNS.map((c) => scores[c]);
  if (v.every((x) => x === '' || x == null)) return '';
  const [a, b, c, f, s] = v.map((x) => Number(x) || 0);
  return Math.round(Math.round((((a + b + c) / 3) * 0.2 + f * 0.3 + s * 0.5) * 100) / 100);
}

export const todayJakarta = (now = new Date()) => new Date(now.getTime() + 7 * 3600e3).toISOString().slice(0, 10);

// One line per student for the class list.
// openTasks: the tasks this grade has instructions for, so nobody "misses" a task that was never given.
export function classRows({ students, classData, tasks, strikes, xp, final, openTasks }) {
  const by = (res, pick) => new Map(((res && res.students) || []).map((s) => [String(s.no), pick(s)]));
  const meetings = (classData && classData.meetings) || [];
  const att = by(classData, (s) => {
    const marks = meetings.map((m) => s.attendance['m' + m.number]).filter(Boolean);
    return marks.length ? Math.round((marks.filter((x) => x === 'Present').length / marks.length) * 100) : null;
  });
  const missing = by(tasks, (s) => openTasks.filter((k) => !s.tasks[k]));
  const strikeOf = by(strikes, (s) => s.total), xpOf = by(xp, (s) => s.Total), scoreOf = by(final, (s) => s.calc['Final Score']), examOf = by(final, (s) => Number(s.scores.ASAT) > 0);
  return ((students && students.students) || []).map((s) => {
    const no = String(s.no);
    return { no: s.no, name: s.name, attendance: att.get(no) ?? null, missing: missing.has(no) ? missing.get(no) : openTasks, strikes: strikeOf.get(no) || 0, xp: xpOf.get(no) || 0, score: scoreOf.get(no) ?? '', exam: examOf.get(no) || false };
  });
}
// One class as rows for the Excel file: every score, then the days counted by status.
export function reportRows({ final, chapters, classData, exam }) {
  const num = (v) => (v === '' || v == null || !Number.isFinite(Number(v)) ? '' : Number(v));
  const by = (res) => new Map(((res && res.students) || []).map((s) => [String(s.no), s]));
  const marks = chapters.map(by), days = by(classData), meetings = (classData && classData.meetings) || [];
  const head = ['No', 'Name', ...[1, 2, 3].flatMap((n) => [...COLUMNS.map((c) => `Ch ${n} ${c}`), `Chapter ${n}`]), exam, 'Final score', ...STATUSES, 'Attendance %'];
  return [head, ...final.students.map((s) => {
    const no = String(s.no), a = (days.get(no) || {}).attendance || {};
    const got = meetings.map((m) => a['m' + m.number]).filter(Boolean).map((v) => (v === 'Permission' ? 'Permit' : v));
    const count = STATUSES.map((t) => got.filter((v) => v === t).length);
    return [Number(s.no), s.name, ...marks.flatMap((m, i) => [...COLUMNS.map((c) => num(((m.get(no) || {}).scores || {})[c])), num(s.calc['Chapter ' + (i + 1)])]),
      num(s.scores.ASAT), num(s.calc['Final Score']), ...count, got.length ? Math.round((count[0] / got.length) * 100) : ''];
  })];
}
export const SORTS = {
  no: (a, b) => a.no - b.no,
  score: (a, b) => (b.score === '' ? -1 : b.score) - (a.score === '' ? -1 : a.score) || a.no - b.no,
  xp: (a, b) => b.xp - a.xp || a.no - b.no,
  help: (a, b) => b.strikes * 3 + b.missing.length - (a.strikes * 3 + a.missing.length) || (a.attendance ?? 100) - (b.attendance ?? 100) || a.no - b.no,
};

export const PLACES = [
  ...[1, 2, 3].flatMap((n) => [['assign' + n, `Chapter ${n}: tasks`], [String(n), `Chapter ${n}: lessons`]]),
  ['reading', 'Reading'], ['video', 'Videos'],
];
