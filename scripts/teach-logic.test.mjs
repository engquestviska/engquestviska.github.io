// Run: node --test scripts/teach-logic.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { SORTS, chapterScore, classRows, groupWork, listWork, placePaste, readPaste, readScore, todayJakarta } from '../teach/js/logic.js';

const sub = (subId, studentNo, task, status, timestamp) => ({ subId, className: 'XE1', studentNo, studentName: 'S' + studentNo, task, status, timestamp });

test('photos of one task become one item; waiting is oldest first, checked newest first', () => {
  const g = groupWork([sub('5', 1, 'C1T1', 'pending', '2027-01-12 08:00'), sub('4', 1, 'C1T1', 'pending', '2027-01-12 08:00'), sub('3', 2, 'C1T1', 'pending', '2027-01-10 08:00'),
    sub('2', 3, 'C1T2', 'reviewed', '2027-01-09 08:00'), sub('6', 3, 'C1T2', 'pending', '2027-01-09 08:00'), sub('1', 4, 'C2T1', 'rejected', '2027-01-11 08:00'), sub('9', 4, 'bad', 'pending', '')]);
  assert.deepEqual(listWork(g, 'wait', '').map((x) => x.studentNo), [2, 1]);
  assert.deepEqual(g.find((x) => x.studentNo === 1).photos, [4, 5]);
  assert.deepEqual(listWork(g, 'done', '').map((x) => [x.studentNo, x.status]), [[4, 'back'], [3, 'done']]);
  assert.equal(listWork(g, 'wait', 'XE2').length, 0);
});
test('scores as typed', () => {
  assert.deepEqual(['', ' 85 ', '85,5', '100', '0', '101', '-1', 'abc'].map(readScore), ['', 85, 85.5, 100, 0, null, null, null]);
});
test('pasting a column or a block from Excel', () => {
  assert.deepEqual(readPaste('80\r\n90\r\n'), [['80'], ['90']]);
  const p = placePaste(readPaste('80\t90\nx\t70\n60\t50'), 1, 4, 3, 5);
  assert.deepEqual(p.cells, [{ row: 1, col: 4, value: 80 }]);
  assert.equal(p.bad, 1);
  assert.equal(p.outside, 4);
  // An empty line in the middle clears that box and keeps the rest in place.
  assert.deepEqual(placePaste(readPaste('80\n\n70'), 0, 0, 5, 1).cells.map((c) => c.value), [80, '', 70]);
});
test('chapter score matches the server rule', () => {
  assert.equal(chapterScore({ 'Task 1': 90, 'Task 2': 85, 'Task 3': 95, Formative: 80, Summative: 88 }), 86);
  assert.equal(chapterScore({ 'Task 1': 90, 'Task 2': '', 'Task 3': '', Formative: '', Summative: '' }), 6);
  assert.equal(chapterScore({ 'Task 1': '', 'Task 2': '', 'Task 3': '', Formative: '', Summative: '' }), '');
});
test('class list: who needs help comes first', () => {
  const s = (no, extra) => ({ no, name: 'S' + no, ...extra });
  const rows = classRows({
    students: { students: [s(1), s(2), s(3)] },
    classData: { meetings: [{ number: 1 }, { number: 2 }], students: [s(1, { attendance: { m1: 'Present', m2: 'Present' } }), s(2, { attendance: { m1: 'Absent', m2: 'Present' } }), s(3, { attendance: {} })] },
    openTasks: ['C1T1', 'C1T2'],
    tasks: { taskKeys: ['C1T1', 'C1T2', 'C3T1'], students: [s(1, { tasks: { C1T1: true, C1T2: true } }), s(2, { tasks: { C1T1: true } })] },
    strikes: { students: [s(1, { total: 1 })] }, xp: { students: [s(1, { Total: 30 })] }, final: { students: [s(1, { calc: { 'Final Score': 80 }, scores: { ASAT: 0 } })] },
  });
  assert.deepEqual(rows.map((r) => [r.attendance, r.missing.length, r.strikes]), [[100, 0, 1], [50, 1, 0], [null, 2, 0]]);
  assert.deepEqual(rows.slice().sort(SORTS.help).map((r) => r.no), [1, 3, 2]);
  assert.deepEqual(rows.slice().sort(SORTS.score).map((r) => r.no), [1, 2, 3]);
});
test('today is the Jakarta date', () => assert.equal(todayJakarta(new Date('2027-01-12T18:00:00Z')), '2027-01-13'));

test('the Excel report: every score as a number, blanks stay blank, days counted', async () => {
  const { reportRows } = await import('../teach/js/logic.js');
  const { workbook } = await import('../teach/js/xlsx.js');
  const final = { students: [{ no: 1, name: "RO'UF & <A>", scores: { ASAT: 74 }, calc: { 'Chapter 1': 87.5, 'Chapter 2': '', 'Chapter 3': '', 'Final Score': 40 } }] };
  const chapters = [{ students: [{ no: 1, scores: { 'Task 1': 85.5, 'Task 2': '', 'Task 3': 0, Formative: 90, Summative: '88' } }] }, { students: [] }, { students: [] }];
  const classData = { meetings: [{ number: 1 }, { number: 2 }, { number: 3 }, { number: 4 }], students: [{ no: 1, attendance: { m1: 'Present', m2: 'Permission', m3: 'Absent', m4: '' } }] };
  const rows = reportRows({ final, chapters, classData, exam: 'ASAT' });
  assert.equal(rows[0].length, rows[1].length);
  const at = (h) => rows[1][rows[0].indexOf(h)];
  assert.deepEqual(['Ch 1 Task 1', 'Ch 1 Task 2', 'Ch 1 Task 3', 'Ch 1 Summative', 'Chapter 1', 'Chapter 2', 'ASAT', 'Final score', 'Present', 'Permit', 'Absent', 'Attendance %'].map(at), [85.5, '', 0, 88, 87.5, '', 74, 40, 1, 1, 1, 33]);
  const file = workbook([{ name: 'X E-1', rows }, { name: 'XI F-9', rows }]);
  assert.deepEqual([...file.slice(0, 2)], [80, 75]);
  if (process.env.XLSX_OUT) (await import('node:fs')).writeFileSync(process.env.XLSX_OUT, file);
});
