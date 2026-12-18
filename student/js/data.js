// Loads a student's data in one trip and keeps a copy on the phone for the next visit.
import { bundle, me, saveData, savedData } from './api.js';
import { CHAPTERS, attendance, buildChapters, finalScore, gradeOf, level, serverChapter } from './logic.js';

const mine = (res) => ((res && res.students) || []).find((s) => String(s.no) === String(me().studentNo)) || null;

function coreCalls(grade) {
  return [
    { action: 'getFinalScores' }, { action: 'getAllActiveness' }, { action: 'getMySubmissions' }, { action: 'getTaskStatus' },
    { action: 'getStudentStrikes' }, { action: 'getClassData' }, { action: 'getAnnouncement' }, { action: 'getSemester' },
    { action: 'getMyEvents' }, { action: 'getUnitNames', grade },
    ...CHAPTERS.map((n) => ({ action: 'getMaterials', grade, chapter: 'assign' + n })),
    ...CHAPTERS.map((n) => ({ action: 'getChapterScores', chapter: serverChapter(n) })),
  ];
}

const list = (res) => (res && res.materials) || [];

// Only this student's own rows are kept, so classmates' scores are never stored on the phone.
function shape(r) {
  const [final, xp, submissions, ticks, strikes, classData, news, semester, events, units] = r;
  const files = r.slice(10, 13), marks = r.slice(13, 16);
  const no = me().studentNo;
  const grade = gradeOf(me().className);
  const assignments = {}, chapterScores = {};
  CHAPTERS.forEach((n, i) => { assignments[n] = list(files[i]); chapterScores[n] = mine(marks[i]); });
  const x = mine(xp);
  const forMe = news && (news.title || news.body) && ['both', grade, ''].includes(String(news.audience || 'both'));
  return {
    at: Date.now(),
    chapters: buildChapters({ names: (units && units.names) || [], submissions, ticks: (ticks && ticks.tasks) || {}, assignments, chapterScores }),
    chapterScores,
    score: finalScore(final, no),
    exam: (semester && semester.examLabel) || 'Final exam',
    semester: semester && semester.semester ? 'Semester ' + semester.semester : '',
    xp: x ? { total: x.Total, ...level(x.Total), from: xpParts(x) } : { total: 0, ...level(0), from: [] },
    attendance: attendance(classData, no),
    strikes: strikes && Number.isFinite(strikes.total) ? strikes.total : 0,
    events: (events && events.events) || [],
    announcement: forMe ? { title: news.title || 'Announcement', body: news.body || '' } : null,
  };
}

function xpParts(x) {
  const parts = [['New words', x.VocabularyBox, 2], ['Answering', x.Answering, 5], ['Presenting', x.Presenting, 20],
    ['Doing tasks', x.DoingTask, 20], ['Helping others', x.HelpingHand, 20], ['Quiz', x.Quiz, 10]]
    .filter(([, n]) => n > 0).map(([name, n, each]) => ({ name, points: n * each }));
  const given = {};
  for (const a of x.CustomAwards || []) given[a.reason] = (given[a.reason] || 0) + a.points * a.count;
  return parts.concat(Object.entries(given).map(([name, points]) => ({ name, points })));
}

export const loadSaved = () => savedData();

export async function loadCore() {
  const results = await bundle(coreCalls(gradeOf(me().className)));
  if (!me()) return null; // logged out while waiting
  // Without scores and submissions the screens would show wrong zeros, so treat that as a failed load.
  for (const i of [0, 2]) if (!results[i] || results[i].error) throw new Error((results[i] && results[i].error) || 'Could not load');
  const d = shape(results);
  saveData(d);
  return d;
}

export async function loadLearn() {
  const grade = gradeOf(me().className);
  const keys = [...CHAPTERS.map(String), 'reading', 'video'];
  const res = await bundle([...keys.map((chapter) => ({ action: 'getMaterials', grade, chapter })), { action: 'getVocabulary' }, { action: 'getOldLessons', grade }]);
  if (!me()) throw new Error('Logged out');
  return {
    chapters: CHAPTERS.map((n, i) => list(res[i])),
    reading: list(res[3]),
    video: list(res[4]),
    words: res[5] && res[5].success ? res[5] : null,
    // Last semester's files, shown only when the student opens the closed "Semester 1" section.
    old: res[6] && res[6].count ? { names: res[6].names || [], chapters: res[6].chapters.map((m) => list({ materials: m })), reading: list({ materials: res[6].reading }), video: list({ materials: res[6].video }) } : null,
  };
}
