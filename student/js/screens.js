// What each of the five screens shows. Every function takes the loaded data and returns HTML.
import { chip, empty, esc, group, icon, row, segments, skeleton, value } from './ui.js';
import { PASS, chapterParts, classLabel, currentChapter, firstName, nextTask, niceDate, taskCounts } from './logic.js';

const title = (text, sub = '') => `<div class="title"><h1>${esc(text)}</h1>${sub ? `<p>${esc(sub)}</p>` : ''}</div>`;
const taskName = (t) => `Chapter ${t.ch}, Task ${t.n}`;
const has = (v) => v !== '' && v != null;
const photos = (n) => n + (n === 1 ? ' photo' : ' photos');

export function eventRow(e) {
  // The server writes "C1 Task 2 · Score 90"; students read it as a plain sentence.
  const detail = String(e.detail || '').replace(/\bC(\d) /g, 'Chapter $1, ').replace(/ · /g, '. ');
  const go = { send: 'tasks', levelxp: 'me', materials: 'learn', assignments: 'tasks', attendance: 'me', strikes: 'me', reading: 'learn', video: 'learn' }[e.link];
  const when = `<span class="when">${esc(niceDate(e.at))}</span>`;
  return row({ title: String(e.title).replace(/ XP$/, ' points'), sub: detail, end: when, act: go ? 'go' : '', data: go ? `data-id="${go}"` : '' });
}

export function home(d, s) {
  if (!d) return title('Hi, ' + firstName(s.me), classLabel(s.me.className)) + skeleton();
  const next = nextTask(d.chapters);
  const counts = taskCounts(d.chapters);
  const waiting = d.chapters.flatMap((c) => c.tasks).filter((t) => t.status === 'wait').length;
  const hero = next
    ? `<p class="kicker">${next.status === 'back' ? 'Your teacher sent this back' : 'Do this next'}</p><h2>${esc(taskName(next))}</h2>
       <p>${next.status === 'back' ? 'Fix your work, then send new photos.' : esc(next.file.title)}</p>
       <button type="button" class="btn" data-act="task" data-id="${next.key}">Open this task</button>`
    : `<p class="kicker">Nothing to do now</p><h2>${counts.total ? 'All your work is sent' : 'No tasks yet'}</h2>
       <p>${waiting ? `Your teacher is checking ${waiting === 1 ? '1 task' : waiting + ' tasks'}.` : counts.total ? 'Nice work. New tasks will show up here.' : 'When your teacher gives a task, it shows up here.'}</p>
       <button type="button" class="btn quiet" data-act="go" data-id="tasks">See my tasks</button>`;
  const score = d.score && has(d.score.final) ? d.score.final : null;
  // The teacher's notice already has its own box.
  const news = d.events.filter((e) => !(d.announcement && e.title === d.announcement.title));
  const fact = (big, small, go) => `<button type="button" data-act="go" data-id="${go}"><b>${esc(big)}</b><span>${small}</span></button>`;
  return title('Hi, ' + firstName(s.me), classLabel(s.me.className) + ', number ' + s.me.studentNo) +
    `<div class="two">
      <div>
        <section class="card hero">${hero}</section>
        <div class="facts">${fact(score ?? 'None', score === null ? 'No score yet' : 'Score now', 'scores')}${fact(counts.total ? `${counts.sent} of ${counts.total}` : '0', 'Tasks sent', 'tasks')}${fact(d.attendance.percent === null ? 'None' : d.attendance.percent + '%', 'Attendance', 'me')}</div>
      </div>
      <div>
        ${d.announcement ? group(`<div class="words"><b>${esc(d.announcement.title)}</b><p>${esc(d.announcement.body)}</p></div>`, 'From your teacher') : ''}
        ${group(news.length ? news.slice(0, 4).map(eventRow).join('') + (d.events.length > 4 ? `<button type="button" class="link" data-act="news">See all news</button>` : '')
          : empty('No news yet', 'Scores, points and new lessons will show up here.'), 'What is new')}
      </div>
    </div>`;
}

const WORD = { todo: 'Not sent yet', back: 'Please fix it and send again', wait: 'Your teacher will check it', done: 'Checked' };

export function tasks(d, s) {
  if (!d) return title('Tasks') + skeleton();
  const ch = s.chapter || currentChapter(d.chapters);
  const c = d.chapters[ch - 1];
  const line = (t) => row({
    title: 'Task ' + t.n,
    sub: [t.file ? t.file.title : '', t.photos.length ? photos(t.photos.length) : '', t.score !== null ? 'Score ' + t.score : t.status === 'todo' && t.file ? '' : WORD[t.status]].filter(Boolean).join('. '),
    end: chip(t.status), act: 'task', data: `data-id="${t.key}"`,
  });
  return title('Tasks', c.name ? `Chapter ${ch}: ${c.name}` : 'Chapter ' + ch) +
    segments('chapter', d.chapters.map((x) => [x.ch, 'Chapter ' + x.ch]), ch) +
    group(c.tasks.map(line).join(''), '', 'Tap a task to read it and send your photos.') +
    (c.extra.length ? group(c.extra.map((f, i) => row({ title: f.title, act: 'extra', data: `data-id="${ch}:${i}"` })).join(''), 'More files') : '');
}

export function taskSheet(t) {
  const now = { todo: 'Not sent yet.', back: 'Your teacher sent this back. Fix it, then send new photos.', wait: 'Sent. Your teacher will check it.', done: t.score !== null ? 'Checked. You are done with this task.' : 'Checked by your teacher.' }[t.status];
  const locked = t.status === 'done';
  return `<div class="state">${chip(t.status)}<p>${now}</p>${t.score !== null ? `<b class="mark">${t.score}</b>` : ''}</div>
    ${t.file ? `<button type="button" class="btn quiet wide" data-act="read">${icon('learn')}Read the instructions</button>` : '<p class="note">No file for this task. Follow what your teacher said in class.</p>'}
    ${t.photos.length ? `<h3>Your photos</h3><div class="thumbs" id="sentPhotos">${t.photos.map((p) => `<figure><button type="button" class="thumb" data-act="big" data-id="${p.id}" aria-label="Open photo"></button>${locked ? '' : `<button type="button" class="link danger" data-act="unsend" data-id="${p.id}">Delete</button>`}</figure>`).join('')}</div>` : ''}
    ${locked ? '' : `<div id="sender"></div>`}`;
}

export function scores(d) {
  if (!d) return title('Scores') + skeleton();
  const s = d.score;
  if (!s || !has(s.final)) return title('Scores', d.semester) + group(empty('No scores yet', 'Your first score will show up here after your teacher checks your work.'));
  const ok = s.final >= PASS;
  // Before the exam the number is always low, because the exam counts as 0 until then.
  const early = !ok && !Number(s.exam);
  return title('Scores', d.semester) +
    `<div class="two"><div>
      <section class="card final"><b>${esc(s.final)}</b><div><h2>Your score now</h2><p class="${ok ? 'good' : early ? '' : 'low'}">${early ? `It goes up with every task and test. The ${esc(d.exam)} and parts you have not done count as 0 for now.` : ok ? 'You pass. The pass score is ' + PASS + '.' : `You need ${PASS - s.final} more to pass. The pass score is ${PASS}.`}</p>${s.rank ? `<p>Number ${s.rank} of ${s.of} in your class</p>` : ''}</div></section>
      </div><div>
      ${group(d.chapters.map((c, i) => row({ title: 'Chapter ' + c.ch, sub: c.name, end: value(has(s.chapters[i]) ? s.chapters[i] : 'None'), act: 'marks', data: `data-id="${c.ch}"` })).join('') +
        row({ title: d.exam, sub: 'The exam at the end of the semester', end: value(Number(s.exam) ? s.exam : 'None') }), '', 'Tap a chapter to see each score.')}
      <button type="button" class="link" data-act="how">How is my score counted?</button>
    </div></div>`;
}

export function marksSheet(d, ch) {
  const c = d.chapters[ch - 1];
  const parts = chapterParts(d.chapterScores[ch]);
  const none = parts.every((p) => !has(p.value));
  if (none) return empty('No scores in this chapter yet', 'They show up here after your teacher adds them.');
  const missing = parts.some((p) => !Number(p.value));
  const final = d.score ? d.score.chapters[ch - 1] : '';
  return `<div class="card">${parts.map((p) => row({ title: p.name, sub: Number(p.value) ? '' : 'Not done yet', end: value(Number(p.value) ? p.value : 0) })).join('')}
    ${row({ title: 'Chapter score', sub: c.name, end: value(has(final) ? final : 0) })}</div>
    ${missing ? '<p class="note">A part that is not done counts as 0. Finish it and your score goes up.</p>' : ''}`;
}

export const howSheet = (exam) => `<div class="words"><h3>One chapter</h3></div>
  <div class="card">${row({ title: '3 tasks together', end: value('20%') })}${row({ title: 'Formative', end: value('30%') })}${row({ title: 'Summative', end: value('50%') })}</div>
  <div class="words"><h3>Your score now</h3><p>It is the average of the chapters you have scores in, plus the ${esc(exam)}. The exam counts as 0 until you take it, so your score looks low before the exam. That is normal.</p></div>`;

const TYPES = [['', 'Not sure'], ['noun', 'Noun'], ['verb', 'Verb'], ['adjective', 'Adjective'], ['adverb', 'Adverb'], ['other', 'Other']];
export const typeSelect = (id, current = '') => `<select id="${id}">${TYPES.map(([v, l]) => `<option value="${v}"${v === current ? ' selected' : ''}>${l}</option>`).join('')}</select>`;
const typeName = (t) => (TYPES.find(([v]) => v && v === String(t || '').toLowerCase()) || ['', ''])[1];

export function learn(d, s) {
  const tab = s.learnTab || 'lessons';
  const top = title('Learn') + segments('learn', [['lessons', 'Lessons'], ['words', 'My words']], tab);
  const L = s.learn;
  if (!L) return top + (s.learnError ? group(`<div class="empty"><b>Could not load this page</b><p>${esc(s.learnError)}</p><button type="button" class="btn quiet" data-act="retry">Try again</button></div>`) : skeleton());
  if (tab === 'words') return top + words(L.words, s);
  const names = d ? d.chapters.map((c) => c.name) : [];
  const files = (arr, key) => arr.map((f, i) => row({ title: f.title, act: 'file', data: `data-id="${key}:${i}"` })).join('');
  const parts = L.chapters.map((arr, i) => (arr.length ? group(files(arr, 'c' + i), `Chapter ${i + 1}${names[i] ? ': ' + names[i] : ''}`) : '')).join('') +
    (L.reading.length ? group(files(L.reading, 'reading'), 'Reading') : '') + (L.video.length ? group(files(L.video, 'video'), 'Videos') : '');
  const O = L.old;
  const count = O ? O.chapters.reduce((n, a) => n + a.length, 0) + O.reading.length + O.video.length : 0;
  // Last semester stays out of the way: one closed line, opened only on purpose.
  const old = !O ? '' : group(row({ title: s.oldOpen ? 'Hide Semester 1 lessons' : 'Semester 1 lessons', sub: count + (count === 1 ? ' file' : ' files') + ' from last semester', act: 'old' })) +
    (!s.oldOpen ? '' : O.chapters.map((arr, i) => (arr.length ? group(files(arr, 'oc' + i), `Semester 1, Chapter ${i + 1}${O.names[i] ? ': ' + O.names[i] : ''}`) : '')).join('') +
      (O.reading.length ? group(files(O.reading, 'oreading'), 'Semester 1, Reading') : '') + (O.video.length ? group(files(O.video, 'ovideo'), 'Semester 1, Videos') : ''));
  return top + (parts ? `<div class="columns">${parts}</div>` : group(empty('No lessons yet', 'Slides and files from your teacher will show up here.'))) + old;
}

function words(w, s) {
  if (!w) return group(`<div class="empty"><b>Could not load your words</b><button type="button" class="btn quiet" data-act="retry">Try again</button></div>`);
  const left = w.weeklyRemaining;
  const q = (s.wordSearch || '').toLowerCase();
  const all = w.words.slice().reverse();
  const shown = q ? all.filter((x) => (x.english + ' ' + x.indonesian).toLowerCase().includes(q)) : all;
  const form = left > 0
    ? `<form class="card add" data-form="word"><label>English word<input id="wEn" autocomplete="off" autocapitalize="none" maxlength="60" required></label>
        <label>Meaning in Indonesian<input id="wId" autocomplete="off" autocapitalize="none" maxlength="80" required></label>
        <label>Word type${typeSelect('wType')}</label><p class="error" id="wError" role="alert"></p><button class="btn">Add word</button></form>
        <p class="note">Each word gives you 2 points. You can add ${left} more this week.</p>`
    : `<section class="card">${empty('You added ' + w.weeklyCap + ' words this week', w.nextSlotAt ? 'Great work. You can add more on ' + niceDate(new Date(w.nextSlotAt + 7 * 3600e3).toISOString()) + '.' : 'Great work. You can add more next week.')}</section>`;
  return `<div class="two"><div>${form}</div><div>
    ${w.words.length > 8 ? `<label class="search"><span class="sr">Find a word</span><input id="wSearch" type="search" placeholder="Find a word" value="${esc(s.wordSearch || '')}"></label>` : ''}
    ${group(shown.length ? shown.map((x) => row({ title: x.english, sub: x.indonesian, end: `<span class="when">${typeName(x.type)}</span>`, act: 'word', data: `data-id="${esc(x.english)}"` })).join('')
      : empty(q ? 'No word found' : 'No words yet', q ? 'Try other letters.' : 'Add the first word you learned today.'), w.words.length ? w.words.length + (w.words.length === 1 ? ' word' : ' words') : 'My words')}
  </div></div>`;
}

export const wordSheet = (w) => `<p class="big-word">${esc(w.indonesian)}</p><label class="field">Word type${typeSelect('editType', String(w.type || '').toLowerCase())}</label>
  <button type="button" class="btn wide" data-act="saveType">Save</button><button type="button" class="btn quiet wide danger" data-act="removeWord">Delete this word</button><p class="note">Deleting a word takes back its 2 points.</p>`;

const WHATSAPP = {
  XE1: 'F24neQIpmgmGn98HZStemi', XE2: 'J5IWYsJ85CtKiGyOHvcv3f', XE3: 'L8h94zuFMNWGU6xz1LI2oX', XE4: 'IoqDsttUr9KF7j83nf7TI2', XE5: 'JQMuAGvlbECD5ojOoCZJ8i',
  XIF7: 'HcMUXxFggeL4cKE5yyXoPQ', XIF8: 'JqQIDurQooKLO1SIDDQI9P', XIF9: 'Jb9eNXQnsBiDwQMLJqUaHG',
};

export function meScreen(d, s) {
  const m = s.me;
  const top = title(m.name, classLabel(m.className) + ', number ' + m.studentNo);
  if (!d) return top + skeleton() + account(m);
  const a = d.attendance, x = d.xp;
  return top + `<div class="two"><div>
    <section class="card level"><h2>Level ${x.level}</h2><p>${x.need - x.into} more points to level ${x.level + 1}</p>
      <div class="bar" role="img" aria-label="${x.into} of ${x.need} points"><i style="width:${Math.round((x.into / x.need) * 100)}%"></i></div>
      <button type="button" class="link" data-act="points">Where my points come from</button></section>
    ${group(row({ title: 'Attendance', sub: a.total ? `${a.present} of ${a.total} meetings` : 'No meetings yet', end: value(a.percent === null ? 'None' : a.percent + '%'), act: a.total ? 'attendance' : '' }) +
      row({ title: 'Strikes', sub: d.strikes ? 'Talk to your teacher about it' : 'No warnings. Keep it up.', end: value(d.strikes + ' of 3') }))}
  </div><div>${account(m)}</div></div>`;
}

const outside = (href, title_, sub) => `<a class="row" href="${href}" target="_blank" rel="noopener"><span class="row-text"><b>${title_}</b><small>${sub}</small></span>${icon('next')}</a>`;
const account = (m) => group(
  (WHATSAPP[m.className] ? outside('https://chat.whatsapp.com/' + WHATSAPP[m.className], 'Class WhatsApp group', 'Open the group') : '') +
  (/Android/i.test(navigator.userAgent) ? outside('../app.html', 'EngQuest app', 'Get it for your Android phone') : '') +
  row({ title: 'Change my password', act: 'password' })) +
  '<button type="button" class="btn quiet wide danger" data-act="logout">Log out</button>';

export const pointsSheet = (x) => `<p class="big-word">${x.total} points</p>` + (x.from.length
  ? `<div class="card">${x.from.map((p) => row({ title: p.name, end: value(p.points) })).join('')}</div>`
  : empty('No points yet', 'Answer in class, send tasks and add words to get points.'));
export const attendanceSheet = (a) => `<div class="card">${a.days.map((x) => row({ title: niceDate(x.date), end: `<span class="chip ${x.status === 'Present' ? 'done' : x.status === 'Absent' ? 'back' : 'todo'}">${x.status}</span>` })).join('')}</div>`;
export const newsSheet = (events) => `<div class="card">${events.map(eventRow).join('')}</div>`;
