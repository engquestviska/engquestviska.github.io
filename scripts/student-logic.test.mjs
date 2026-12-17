// Run: node --test scripts/student-logic.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { attendance, buildChapters, classLabel, currentChapter, driveId, finalScore, firstName, level, nextTask, niceDate, placeFiles, safeLink, taskCounts, youtubeId } from '../student/js/logic.js';

const file = (title) => ({ title, link: 'https://drive.google.com/file/d/x/view' });

test('next task: sent-back work comes before new work', () => {
  const c = buildChapters({ assignments: { 1: [file('a'), file('b')], 2: [file('c')] }, submissions: { statuses: { C1T1: 'approved', C2T1: 'rejected' }, items: [] } });
  assert.equal(nextTask(c).key, 'C2T1');
  assert.equal(currentChapter(c), 2);
});
test('a task without instructions is never pushed as next, and is not counted', () => {
  const c = buildChapters({ assignments: { 1: [file('a')] } });
  assert.equal(nextTask(c).key, 'C1T1');
  assert.deepEqual(taskCounts(c), { total: 1, sent: 0 });
  assert.equal(nextTask(buildChapters({})), null);
  assert.equal(currentChapter(buildChapters({})), 1);
});
test('work handed in on paper counts as done; a 0 does not', () => {
  const c = buildChapters({ ticks: { C1T1: true }, chapterScores: { 1: { scores: { 'Task 1': 0, 'Task 2': 80, 'Task 3': 0 } } } });
  assert.deepEqual(c[0].tasks.map((t) => t.status), ['done', 'done', 'todo']);
  assert.deepEqual(c[0].tasks.map((t) => t.score), [null, 80, null]);
});
test('one approved photo of a task is enough for Done; a sent-back one wins', () => {
  const task = (a, b) => buildChapters({ submissions: { statuses: { C1T1: b }, items: [{ id: 1, task: 'C1T1', status: a }, { id: 2, task: 'C1T1', status: b }] } })[0].tasks[0].status;
  assert.equal(task('approved', 'pending'), 'done');
  assert.equal(task('rejected', 'approved'), 'back');
  assert.equal(task('pending', 'pending'), 'wait');
});
test('files go to the task their title names, the rest in order', () => {
  const p = placeFiles([file('Grammar Exercise'), file('Task 1'), file('Task 3 Past Simple'), file('Word list')]);
  assert.deepEqual(p.slots.map((f) => f.title), ['Instructions', 'Grammar Exercise', 'Past Simple']);
  assert.deepEqual(p.extra.map((f) => f.title), ['Word list']);
  assert.deepEqual(placeFiles([]), { slots: [null, null, null], extra: [] });
});
test('levels follow the server curve', () => {
  assert.deepEqual(level(0), { level: 1, into: 0, need: 10 });
  assert.deepEqual(level(10), { level: 2, into: 0, need: 15 });
  assert.deepEqual(level(24), { level: 2, into: 14, need: 15 });
});
test('attendance skips meetings that were not marked', () => {
  const a = attendance({ meetings: [{ number: 1, date: 'a' }, { number: 2, date: 'b' }, { number: 3, date: 'c' }], students: [{ no: 7, attendance: { m1: 'Present', m3: 'Sick' } }] }, '7');
  assert.equal(a.total, 2);
  assert.equal(a.percent, 50);
  assert.equal(attendance(null, 7).percent, null);
});
test('rank is the same from a full class or from the server', () => {
  const s = (no, avg) => ({ no, scores: { ASAT: 0 }, calc: { 'Final Score': avg === '' ? '' : Math.round(avg), Average: avg, 'Chapter 1': avg } });
  assert.equal(finalScore({ students: [s(1, 90), s(2, 80.2), s(3, 80.4), s(4, '')] }, 2).rank, 3);
  assert.equal(finalScore({ students: [s(1, 90), s(4, '')] }, 4).rank, null);
  assert.equal(finalScore({ students: [s(2, 80)], rank: 5, ranked: 30 }, 2).of, 30);
  assert.equal(finalScore({ students: [] }, 2), null);
});
test('links: only web links, and the right ids', () => {
  assert.equal(driveId('https://drive.google.com/file/d/AB_c-1/view'), 'AB_c-1');
  assert.equal(youtubeId('https://www.youtube.com/watch?v=abcdef12345'), 'abcdef12345');
  assert.equal(safeLink('javascript:alert(1)'), '');
});
test('dates and names read naturally', () => {
  const now = new Date('2027-01-12T20:00:00Z'); // already 13 January in Jakarta
  assert.equal(niceDate('2027-01-13 01:00', now), 'Today');
  assert.equal(niceDate('2027-01-12', now), 'Yesterday');
  assert.equal(niceDate('2027-01-04', now), 'Mon, 4 Jan');
  assert.equal(classLabel('XIF7'), 'XI F-7');
  assert.equal(classLabel('XE1'), 'X E-1');
  assert.equal(firstName({ name: 'RAKA CONTOH' }), 'Raka');
});
