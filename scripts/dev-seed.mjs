// Made-up classes for the test copy. No real student appears here.
const FIRST = ['Adit', 'Bella', 'Candra', 'Dewi', 'Eka', 'Farhan', 'Raka', 'Gita', 'Hana', 'Ilham', 'Jihan', 'Kevin', 'Laras', 'Miko', 'Nadia', 'Oscar', 'Putri', 'Qori', 'Rani', 'Satria', 'Tara', 'Umar', 'Vina', 'Wahyu', 'Yoga', 'Zahra', 'Bayu', 'Citra', 'Dimas', 'Elang', 'Fitri', 'Galih', 'Indah', 'Joko', 'Kirana', 'Lukman'];
const LAST = ['Contoh', 'Percobaan', 'Latihan', 'Pretend'];
const CLASSES = [['XE1', '10'], ['XE2', '10'], ['XE3', '10'], ['XE4', '10'], ['XE5', '10'], ['XIF7', '11'], ['XIF8', '11'], ['XIF9', '11']];

// Test values for this throwaway copy only.
const TEACHER = { username: 'teacher', password: 'test-teacher' };
const STUDENT_PASSWORD = 'test-student';

// A plain 320x420 picture, so "your photos" has something to show.
const PHOTO = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAgAAAAKCAIAAAAGpYjXAAAAFElEQVR4nGP8//8/AwMDEwMDw+ABAJgHAxMrJwgHAAAAAElFTkSuQmCC';

// A made-up page of handwriting, so the teacher has something to look at.
const picture = (n) => new TextEncoder().encode(`<svg xmlns="http://www.w3.org/2000/svg" width="900" height="1200"><rect width="900" height="1200" fill="#fdfbf3"/>${Array.from({ length: 17 }, (_, i) => `<path d="M60 ${170 + i * 58}H840" stroke="#b9cbe6"/>`).join('')}<g font-family="Segoe Print, cursive" fill="#26324d"><text x="70" y="110" font-size="40">Pretend work, page ${(n % 10) + 1}</text>${['Last holiday I went to the beach', 'with my family. We left early in', 'the morning and arrived at nine.', 'I swam with my little sister and', 'we built a big sand castle.', 'After lunch it rained, so we sat', 'in a small shop and drank tea.', 'It was a short trip, but I was', 'very happy that day.'].map((l, i) => `<text x="70" y="${215 + i * 58}" font-size="34">${l}</text>`).join('')}</g></svg>`);

// The same "random" numbers on every start, so screens can be compared.
let n = 7;
const dice = (min, max) => { n = (n * 1103515245 + 12345) % 2147483648; return min + Math.floor((n / 2147483648) * (max - min + 1)); };
const daysAgo = (d) => new Date(Date.now() + 7 * 3600e3 - d * 864e5).toISOString().slice(0, 10);

export async function seed({ db, act, storage, seedTeacher, createClassAccounts, studentChangePassword }) {
  await seedTeacher(db, TEACHER.username, TEACHER.password);
  const t = (action, p) => act(action, { ...TEACHER, ...p });
  await db.run([
    { sql: "INSERT OR REPLACE INTO settings (key, value) VALUES ('semester', '2')" },
    { sql: "INSERT OR REPLACE INTO settings (key, value) VALUES ('student_auth_required', '1')" },
    ...CLASSES.map(([id, grade]) => ({ sql: 'INSERT INTO classes (id, label, grade) VALUES (?,?,?)', args: [id, id, grade] })),
    ...CLASSES.flatMap(([id], c) => FIRST.map((f, i) => ({
      sql: 'INSERT INTO students (class_id, student_no, name, nickname) VALUES (?,?,?,?)', args: [id, i + 1, `${f} ${LAST[(i + c) % 4]}`, f],
    }))),
    { sql: 'INSERT INTO xp (student_id) SELECT id FROM students WHERE id NOT IN (SELECT student_id FROM xp)' },
  ]);

  // The sample class XE1 and XIF7 are in the middle of chapter 2.
  const rows = await db.query("SELECT id, class_id, student_no FROM students WHERE class_id IN ('XE1','XIF7')");
  const writes = [];
  for (const s of rows) {
    const hero = s.student_no === 7, fresh = s.student_no === 8;
    if (fresh) continue;
    const low = dice(0, 5) === 0;
    const mark = () => (low ? dice(55, 74) : dice(76, 98));
    writes.push({ sql: 'INSERT INTO chapter_scores (student_id, chapter, task1, task2, task3, formative, summative) VALUES (?,?,?,?,?,?,?)', args: [s.id, '4', hero ? 90 : mark(), hero ? 85 : mark(), hero ? 95 : mark(), hero ? 80 : mark(), hero ? 88 : mark()] });
    if (!hero) writes.push({ sql: 'INSERT INTO chapter_scores (student_id, chapter, task1) VALUES (?,?,?)', args: [s.id, '5', mark()] });
    writes.push({ sql: 'UPDATE xp SET answering = ?, presenting = ?, doing_task = ?, quiz = ? WHERE student_id = ?', args: [dice(0, 9), dice(0, 2), dice(1, 4), dice(0, 4), s.id] });
    for (const k of ['C1T1', 'C1T2', 'C1T3']) writes.push({ sql: 'INSERT INTO task_status (student_id, task_key, done) VALUES (?,?,1)', args: [s.id, k] });
    for (let d = 8; d >= 1; d--) writes.push({ sql: 'INSERT INTO attendance (student_id, date, status) VALUES (?,?,?)', args: [s.id, daysAgo(d * 3), hero && d === 4 ? 'Sick' : dice(0, 14) === 0 ? ['Absent', 'Sick', 'Permit'][dice(0, 2)] : 'Present'] });
  }
  await db.run(writes);

  for (const grade of ['10', '11']) {
    const names = grade === '10' ? ['Descriptive Text', 'Recount', 'Procedure'] : ['Narrative Text', 'Analytical Exposition', 'Hortatory Exposition'];
    let nth = 0; // each file needs its own id, because deleting works by id
    const file = (chapter, title) => t('addMaterial', { grade, chapter, title, fileId: `pretend-${grade}-${++nth}x`, fileType: 'PDF' });
    for (let i = 1; i <= 3; i++) await file('assign1', `${names[0]}: exercise ${i}`);
    await file('assign2', 'Write about your last holiday');
    await file('assign2', 'Task 2 Fix the wrong verbs');
    await file('1', `${names[0]} slides`); await file('1', 'Word list');
    await file('2', `${names[1]} slides`);
    await file('reading', 'Short story: The Lost Kite');
  }

  for (const className of ['XE1', 'XIF7']) {
    const me = { className, studentNo: 7 };
    await act('submitTaskPhoto', { ...me, token: await tokenFor(db, className, 7, { createClassAccounts, studentChangePassword }), taskKey: 'C2T1', images: [PHOTO, PHOTO] });
    const [sub] = await db.query("SELECT s.id FROM submissions s JOIN students t ON t.id = s.student_id WHERE t.class_id = ? AND t.student_no = 7 AND s.task_key = 'C2T1'", [className]);
    await t('saveChapterScore', { ...me, chapter: '5', column: 'Task 1', value: 90 });
    await t('reviewTaskSubmission', { subId: sub.id, decision: 'approved' });
    await t('awardXp', { ...me, points: 15, reason: 'Group leader', delta: 1 });
  }
  for (const [en, id, type] of [['journey', 'perjalanan', 'noun'], ['brave', 'berani', 'adjective'], ['quickly', 'dengan cepat', 'adverb'], ['borrow', 'meminjam', 'verb']])
    for (const c of ['XE1', 'XIF7']) await db.run([{ sql: 'INSERT INTO vocabulary (student_id, english, meaning, type, added_at) SELECT id, ?, ?, ?, ? FROM students WHERE class_id = ? AND student_no = 7', args: [en, id, type, daysAgo(2), c] }]);
  // Last semester's files, as the Semester 2 rollover leaves them: only in Learn's closed "Semester 1" section.
  for (const [grade, names] of [['10', ['Report Text', 'Narrative', 'News Item']], ['11', ['Explanation', 'Discussion', 'Review']]]) {
    await db.run([{ sql: 'INSERT OR REPLACE INTO settings (key, value) VALUES (?,?)', args: ['unit_names_s1_' + grade, JSON.stringify(names)] }]);
    for (const [chapter, title] of [['s1:1', names[0] + ' slides'], ['s1:assign1', 'Task 1: ' + names[0]], ['s1:2', names[1] + ' slides'], ['s1:reading', 'Short story: The Old Well']])
      await db.run([{ sql: 'INSERT INTO materials (grade, chapter, title, link, file_type, added_at) VALUES (?,?,?,?,?,?)', args: [grade, chapter, title, `https://drive.google.com/file/d/pretend-s1-${grade}-${chapter.slice(3)}/view`, 'PDF', '2026-09-01'] }]);
  }
  await t('setAnnouncement', { title: 'Bring your dictionary', body: 'We will use it in the next meeting. A phone dictionary is fine.', type: 'info', audience: 'both' });

  // Work waiting to be checked, from both grades.
  const handIn = async (className, no, taskKey, n, back) => {
    const [s] = await db.query('SELECT id FROM students WHERE class_id = ? AND student_no = ?', [className, no]);
    for (let i = 0; i < n; i++) {
      const key = `seed_${className}_${no}_${taskKey}_${i}`;
      await storage.put(key, picture(no * 10 + i));
      await db.run([{ sql: 'INSERT INTO submissions (student_id, task_key, photo_key, mime_type, status, submitted_at) VALUES (?,?,?,?,?,?)', args: [s.id, taskKey, key, 'image/svg+xml', 'pending', daysAgo(back) + ' 09:' + (10 + no)] }]);
    }
    await db.run([{ sql: 'INSERT INTO task_status (student_id, task_key, done) VALUES (?,?,1) ON CONFLICT(student_id, task_key) DO UPDATE SET done = 1', args: [s.id, taskKey] },
      { sql: `UPDATE chapter_scores SET task${taskKey[3]} = NULL WHERE student_id = ? AND chapter = ?`, args: [s.id, String(Number(taskKey[1]) + 3)] }]);
  };
  for (const [c, no, key, n, back] of [['XE1', 1, 'C2T1', 2, 3], ['XE1', 3, 'C2T1', 1, 3], ['XE1', 12, 'C2T2', 3, 1], ['XE1', 20, 'C2T1', 1, 0], ['XIF7', 2, 'C2T1', 2, 2], ['XIF7', 15, 'C2T2', 1, 0]]) await handIn(c, no, key, n, back);
  await t('addStrike', { className: 'XE1', studentNo: 3, reason: 'Phone in class' });

  const fresh = passwords.get('XE1-08');
  return { teacher: { ...TEACHER, label: 'Enter as the teacher', about: 'With pretend classes' }, students: [
    { label: 'Raka, Grade 10', about: 'In the middle of chapter 2', username: 'XE1-07', password: STUDENT_PASSWORD },
    { label: 'Raka, Grade 11', about: 'The same, with the teal colour', username: 'XIF7-07', password: STUDENT_PASSWORD },
    { label: 'Gita, first day', about: 'Must make a password. Has no scores yet', username: 'XE1-08', password: fresh },
  ] };
}

const passwords = new Map();
async function tokenFor(db, className, no, { createClassAccounts, studentChangePassword }) {
  const made = await createClassAccounts(db, className);
  for (const a of made.created) passwords.set(a.username, a.password);
  const username = `${className}-${String(no).padStart(2, '0')}`;
  const r = await studentChangePassword(db, { username, password: passwords.get(username), newPassword: STUDENT_PASSWORD });
  return r.token;
}
