// Saves what the test copy's server answers for its pretend students, for the "EngQuest Test" phone app,
// and what a teacher sees, for the "EngQuest Teacher Test" app. Both work without any server. Run after changing dev-seed.mjs:  node scripts/make-trial-data.mjs
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = path.dirname(path.dirname(fileURLToPath(import.meta.url)));
const OUT = path.join(ROOT, 'native-student/app/src/trial/assets/test-students.json');
const TEACHER_OUT = path.join(ROOT, 'native-teacher/app/src/trial/assets/test-classes.json');
// The Daily Quest questions live with the server code.
const SERVER = process.env.ENGQUEST_SERVER || path.join(path.dirname(ROOT), 'Engquest-turso-lab');
const { questFor } = await import(pathToFileURL(path.join(SERVER, 'pilot/quest/daily-quest.mjs')));
const PORT = '5191', base = `http://localhost:${PORT}`;
const server = spawn(process.execPath, [path.join(ROOT, 'scripts/dev-revamp.mjs')], { env: { ...process.env, PORT, ENGQUEST_SERVER: SERVER }, stdio: ['ignore', 'pipe', 'inherit'] });

try {
  await new Promise((ok, no) => { server.stdout.on('data', ok); server.on('exit', () => no(new Error('server stopped'))); });
  const ask = async (body) => (await fetch(base + '/exec', { method: 'POST', body: JSON.stringify(body) })).json();
  const users = [];
  for (const t of await (await fetch(base + '/test-students.json')).json()) {
    const login = await ask({ action: 'studentLogin', username: t.username, password: t.password });
    const grade = login.student.className.startsWith('XI') ? '11' : '10', token = login.token;
    const replies = {};
    for (const a of ['getFinalScores', 'getAllActiveness', 'getMySubmissions', 'getTaskStatus', 'getStudentStrikes', 'getClassData', 'getAnnouncement', 'getSemester', 'getMyEvents', 'getVocabulary', 'getChronicleStatus']) replies[a] = await ask({ action: a, token });
    replies.getUnitNames = await ask({ action: 'getUnitNames', grade });
    for (const chapter of ['1', '2', '3', 'assign1', 'assign2', 'assign3', 'reading', 'video']) replies['getMaterials|' + chapter] = await ask({ action: 'getMaterials', grade, chapter });
    for (const chapter of ['4', '5', '6']) replies['getChapterScores|' + chapter] = await ask({ action: 'getChapterScores', chapter, token });
    for (const p of replies.getMySubmissions.items) replies['getMyPhoto|' + p.id] = await ask({ action: 'getMyPhoto', id: p.id, token });
    for (const [k, r] of Object.entries(replies)) if (r.error) throw new Error(`${t.username} ${k}: ${r.error}`);
    users.push({ ...t, mustChange: login.mustChange, student: login.student, replies, quests: [4, 5, 6, 7, 8, 9, 10].map((d) => questFor(grade, `2027-01-${String(d).padStart(2, '0')}`)) });
  }
  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, JSON.stringify({ users }));
  console.log(`${users.length} pretend students, ${Math.round(fs.statSync(OUT).size / 1024)} KB`);

  const { username, password } = await (await fetch(base + '/test-teacher.json')).json();
  const replies = {};
  const keep = async (key, body) => {
    const r = await ask({ username, password, ...body });
    if (r.error) throw new Error(`${key}: ${r.error}`);
    replies[key] = r;
  };
  await keep('getTaskSubmissions', { action: 'getTaskSubmissions' });
  await keep('getLeaderboard', { action: 'getLeaderboard', limit: 3 });
  for (const className of ['XE1', 'XE2', 'XE3', 'XE4', 'XE5', 'XIF7', 'XIF8', 'XIF9']) {
    for (const action of ['getClassData', 'getAllActiveness', 'getFinalScores']) await keep(`${action}|${className}`, { action, className });
    for (const chapter of ['4', '5', '6']) await keep(`getChapterScores|${className}|${chapter}`, { action: 'getChapterScores', className, chapter });
  }
  fs.mkdirSync(path.dirname(TEACHER_OUT), { recursive: true });
  fs.writeFileSync(TEACHER_OUT, JSON.stringify({ username, password, replies }));
  console.log(`8 pretend classes, ${Math.round(fs.statSync(TEACHER_OUT).size / 1024)} KB`);
} finally { server.kill(); }
