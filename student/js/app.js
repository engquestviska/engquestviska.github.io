// Puts the screens together: which one is open, what a tap does, and when to load.
import { NetworkError, call, changePassword, endSession, me, startSession, usernameOf, whenLoggedOut } from './api.js';
import { loadCore, loadLearn, loadSaved } from './data.js';
import { checkNew, explain, showLogin } from './login.js';
import { driveId, gradeOf, safeLink, youtubeId } from './logic.js';
import * as S from './screens.js';
import { mountSender } from './sender.js';
import { $, NO_NET, busy, closeSheet, esc, icon, openSheet, setupSheet, toast } from './ui.js';

const TABS = [['home', 'Home'], ['tasks', 'Tasks'], ['scores', 'Scores'], ['learn', 'Learn'], ['me', 'Me']];
const DRAW = { home: S.home, tasks: S.tasks, scores: S.scores, learn: S.learn, me: S.meScreen };
const root = $('#app');

let data = null;
let state = {};
let loadedAt = 0;
let problem = '';

const tab = () => { const t = location.hash.slice(1); return DRAW[t] ? t : 'home'; };
const findTask = (key) => data.chapters.flatMap((c) => c.tasks).find((t) => t.key === key);

// ---------- drawing ----------
function frame() {
  root.innerHTML = `<div class="shell"><header class="topbar"><span></span></header>
    <main id="screen" tabindex="-1"></main>
    <nav class="tabs" aria-label="Main menu"><span class="brand"><img class="logo" src="../logo.jpg" alt="" width="34" height="34">English Quest</span>
    ${TABS.map(([id, label]) => `<a href="#${id}" data-tab="${id}">${icon(id)}<span>${label}</span></a>`).join('')}</nav></div>`;
  $('#screen').addEventListener('submit', onSubmit);
  $('#screen').addEventListener('input', (e) => { if (e.target.id === 'wSearch') { state.wordSearch = e.target.value; draw(); } });
}

let lastHtml = '';
function draw() {
  if (!me()) return;
  const t = tab();
  const note = problem ? `<p class="banner" role="status">${esc(problem)} <button type="button" class="link" data-act="retry">Try again</button></p>` : '';
  const html = note + DRAW[t](data, state);
  const screen = $('#screen');
  if (html === lastHtml && screen.dataset.tab === t) return;
  // A refresh must not wipe what a student is typing.
  const typed = [...screen.querySelectorAll('input[id], select[id]')].map((i) => [i.id, i.value]);
  const focus = document.activeElement && screen.contains(document.activeElement) ? document.activeElement.id : '';
  const sameTab = screen.dataset.tab === t;
  screen.innerHTML = html;
  lastHtml = html;
  screen.dataset.tab = t;
  if (sameTab) {
    for (const [id, v] of typed) { const i = document.getElementById(id); if (i) i.value = v; }
    const f = focus && document.getElementById(focus);
    if (f) { f.focus(); if (f.setSelectionRange && /text|search/.test(f.type)) f.setSelectionRange(f.value.length, f.value.length); }
  }
  const name = TABS.find(([id]) => id === t)[1];
  $('.topbar span').textContent = name;
  document.title = name + ' · English Quest';
  document.querySelectorAll('[data-tab]').forEach((a) => {
    if (a === screen) return;
    if (a.dataset.tab === t) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
  });
}

// ---------- loading ----------
let loading = null;
function refresh() {
  if (loading) return loading;
  loading = loadCore().then((d) => { if (d) { data = d; problem = ''; loadedAt = Date.now(); } })
    .catch((e) => { problem = (e instanceof NetworkError ? 'No internet connection.' : 'Could not load your data.') + (data ? ' This is your last saved data.' : ''); })
    .finally(() => { loading = null; draw(); });
  return loading;
}
async function refreshLearn() {
  state.learnError = '';
  try { state.learn = await loadLearn(); }
  catch { if (!state.learn) state.learnError = NO_NET; }
  draw();
}

function openTab() {
  closeSheet();
  draw();
  scrollTo(0, 0);
  if (tab() === 'learn' && !state.learn) refreshLearn();
  if (Date.now() - loadedAt > 60000) refresh();
}

function start() {
  document.documentElement.dataset.grade = gradeOf(me().className);
  data = loadSaved();
  state = { me: me() };
  problem = '';
  loadedAt = 0;
  lastHtml = '';
  frame();
  openTab();
}
function leave() {
  data = null;
  closeSheet();
  history.replaceState(null, '', location.pathname);
  document.title = 'Log in · English Quest';
  delete document.documentElement.dataset.grade;
  showLogin(root, start);
}

// ---------- sheets ----------
function openFile(f) {
  const id = f.fileId || driveId(f.link);
  // Videos are stored with their YouTube id in a Drive-style link and the type 'yt'.
  const yt = youtubeId(f.link) || (f.fileType === 'yt' ? id : '');
  const link = yt ? 'https://www.youtube.com/watch?v=' + encodeURIComponent(yt) : safeLink(f.link);
  const src = yt ? `https://www.youtube-nocookie.com/embed/${encodeURIComponent(yt)}` : id ? `https://drive.google.com/file/d/${encodeURIComponent(id)}/preview` : '';
  if (!src) { if (link) open(link, '_blank', 'noopener'); else toast('This file cannot be opened. Tell your teacher.'); return; }
  openSheet(f.title, `<iframe src="${src}" title="${esc(f.title)}" allow="fullscreen; encrypted-media" allowfullscreen></iframe>
    <a class="btn quiet wide" href="${yt ? esc(link) : 'https://drive.google.com/uc?export=download&id=' + encodeURIComponent(id)}" target="_blank" rel="noopener">${yt ? 'Open in YouTube' : 'Download'}</a>`, { tall: true });
}

const photoCache = new Map();
async function photo(id) {
  if (!photoCache.has(id)) {
    const res = await call('getMyPhoto', { id });
    if (!res || !res.success) throw new Error('no photo');
    photoCache.set(id, `data:${/^image\/[a-z+]+$/.test(res.mimeType) ? res.mimeType : 'image/jpeg'};base64,${res.dataBase64}`);
  }
  return photoCache.get(id);
}

function openTask(key) {
  const t = findTask(key);
  if (!t) return;
  state.task = key;
  const body = openSheet(`Chapter ${t.ch}, Task ${t.n}`, S.taskSheet(t));
  t.photos.forEach((p) => photo(p.id).then((src) => {
    const b = $(`.thumb[data-id="${p.id}"]`, body);
    if (b) b.innerHTML = `<img src="${src}" alt="Your photo">`;
  }).catch(() => { const b = $(`.thumb[data-id="${p.id}"]`, body); if (b) b.textContent = 'Could not load'; }));
  const box = $('#sender', body);
  if (box) mountSender(box, t, $('#sheet'), async () => {
    await refresh();
    closeSheet();
    toast('Sent. Your teacher will check it.');
  });
}

function passwordSheet() {
  const field = (id, label, kind) => `<label>${label}<input id="${id}" type="password" autocomplete="${kind}" maxlength="64" required></label>`;
  const body = openSheet('Change my password', `<form class="add">${field('pOld', 'Password now', 'current-password')}${field('pNew', 'New password', 'new-password')}${field('pNew2', 'New password again', 'new-password')}<p class="error" role="alert"></p><button class="btn wide">Save</button></form>`);
  $('form', body).addEventListener('submit', async (e) => {
    e.preventDefault();
    const error = $('.error', body), old = $('#pOld').value, next = $('#pNew').value;
    error.textContent = checkNew(next, $('#pNew2').value, old);
    if (error.textContent) return;
    try {
      const res = await busy($('.btn', body), 'Saving', () => changePassword(usernameOf(me()), old, next));
      if (!res.success) { error.textContent = explain(res).replace('username or ', ''); return; }
      startSession(res.token, me());
      closeSheet();
      toast('Your new password is saved.');
    } catch { error.textContent = NO_NET; }
  });
}

// ---------- taps ----------
// Deleting and logging out need a second tap on the same button.
function sure(button, text) {
  if (button.dataset.sure) return true;
  const old = button.textContent;
  button.dataset.sure = '1';
  button.textContent = text;
  setTimeout(() => { if (button.isConnected) { delete button.dataset.sure; button.textContent = old; } }, 4000);
  return false;
}

const ACTS = {
  go: (b) => { closeSheet(); location.hash = b.dataset.id; },
  retry: () => { refresh(); if (tab() === 'learn') { state.learn = null; draw(); refreshLearn(); } },
  chapter: (b) => { state.chapter = Number(b.dataset.id); draw(); },
  learn: (b) => { state.learnTab = b.dataset.id; draw(); },
  task: (b) => openTask(b.dataset.id),
  extra: (b) => { const [c, i] = b.dataset.id.split(':'); openFile(data.chapters[c - 1].extra[i]); },
  read: () => openFile(findTask(state.task).file),
  file: (b) => {
    const [key, i] = b.dataset.id.split(':');
    const from = key[0] === 'o' ? state.learn.old : state.learn, k = key[0] === 'o' ? key.slice(1) : key;
    openFile((k[0] === 'c' ? from.chapters[k.slice(1)] : from[k])[i]);
  },
  old: () => { state.oldOpen = !state.oldOpen; draw(); },
  big: async (b) => {
    const img = b.querySelector('img');
    if (img) { const key = state.task; openSheet('Your photo', `<img class="full" src="${img.src}" alt="Your photo">`, { tall: true, closed: () => openTask(key) }); }
  },
  unsend: async (b) => {
    if (!sure(b, 'Tap again')) return;
    const key = state.task;
    let res;
    try { res = await busy(b, 'Deleting', () => call('deleteMySubmission', { id: b.dataset.id })); } catch { toast(NO_NET); return; }
    await refresh();
    openTask(key);
    toast(res.success ? 'Photo deleted.' : res.error === 'Already approved' ? 'Your teacher already checked it, so it stays.' : 'It did not work. Please try again.');
  },
  marks: (b) => openSheet('Chapter ' + b.dataset.id, S.marksSheet(data, Number(b.dataset.id))),
  how: () => openSheet('How your score is counted', S.howSheet(data.exam)),
  news: () => openSheet('What is new', S.newsSheet(data.events)),
  points: () => openSheet('Where my points come from', S.pointsSheet(data.xp)),
  attendance: () => openSheet('Attendance', S.attendanceSheet(data.attendance)),
  password: passwordSheet,
  word: (b) => { const w = state.learn.words.words.find((x) => x.english === b.dataset.id); state.word = w; openSheet(w.english, S.wordSheet(w)); },
  saveType: async (b) => {
    try { await busy(b, 'Saving', () => call('setVocabularyType', { english: state.word.english, type: $('#editType').value })); } catch { toast(NO_NET); return; }
    await refreshLearn(); closeSheet(); toast('Saved.');
  },
  removeWord: async (b) => {
    if (!sure(b, 'Tap again to delete')) return;
    let res;
    try { res = await busy(b, 'Deleting', () => call('removeVocabulary', { english: state.word.english })); } catch { toast(NO_NET); return; }
    if (!res.success) { toast(res.error); return; }
    await Promise.all([refreshLearn(), refresh()]); closeSheet(); toast('Word deleted.');
  },
  logout: (b) => { if (sure(b, 'Tap again to log out')) { endSession(); leave(); } },
};

async function onSubmit(e) {
  if (e.target.dataset.form !== 'word') return;
  e.preventDefault();
  const en = $('#wEn'), id = $('#wId'), error = $('#wError');
  const word = { english: en.value.trim(), indonesian: id.value.trim(), type: $('#wType').value };
  error.textContent = '';
  if (!word.english || !word.indonesian) { error.textContent = 'Write the word and its meaning.'; return; }
  let res;
  try { res = await busy($('.btn', e.target), 'Adding', () => call('addVocabulary', { words: [word] })); }
  catch { error.textContent = NO_NET; return; }
  if (!res.success || !res.added) {
    const why = res.rejected && res.rejected[0] && res.rejected[0].reason;
    error.textContent = why === 'duplicate' ? 'You already have this word.' : why === 'weekly-cap' ? 'You reached the limit for this week.' : res.error || 'It did not work. Please try again.';
    return;
  }
  en.value = ''; id.value = ''; $('#wType').value = '';
  await Promise.all([refreshLearn(), refresh()]);
  toast(`Added. You got ${res.xp} points.`);
  const again = $('#wEn'); if (again) again.focus();
}

document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-act]');
  if (b && me() && ACTS[b.dataset.act]) ACTS[b.dataset.act](b);
});
addEventListener('hashchange', () => { if (me()) openTab(); });
addEventListener('scroll', () => { const t = $('.topbar'); if (t) t.classList.toggle('on', scrollY > 44); }, { passive: true });
document.addEventListener('visibilitychange', () => { if (!document.hidden && me() && Date.now() - loadedAt > 60000) refresh(); });
addEventListener('online', () => { if (me()) refresh(); });
whenLoggedOut(() => { leave(); toast('Please log in again.'); });

setupSheet();
if (me()) start(); else leave();
