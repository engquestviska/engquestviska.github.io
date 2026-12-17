// The teacher site's frame: log in, the menu, and one screen at a time.
import { NetworkError, isTest, send } from '../../student/js/api.js';
import { $, busy, closeSheet, esc, icon, setupSheet, toast } from '../../student/js/ui.js';
import { attendance } from './attendance.js';
import { check } from './check.js';
import { call, enter, loggedIn, say, whenOut } from './common.js';
import { lessons } from './lessons.js';
import { groupWork } from './logic.js';
import { more, notice, settings } from './more.js';
import { scores } from './scores.js';
import { students } from './students.js';
import { xp } from './xp.js';

// The first four are used every day, so they are the phone's bottom buttons; the rest sit under More.
const PAGES = [['check', 'Check work', check], ['attendance', 'Attendance', attendance], ['scores', 'Scores', scores], ['xp', 'XP', xp],
  ['students', 'Students', students], ['lessons', 'Lessons', lessons], ['notice', 'Notice', notice], ['settings', 'Settings', settings]];
const DAILY = 4;
const root = $('#app');
let dirty = () => false;
let settle = null; // finishes a save that is on its way
let shown = '';

const wanted = () => { const id = location.hash.slice(1); return id === 'more' || PAGES.some(([p]) => p === id) ? id : 'check'; };

function frame() {
  const link = ([id, label], i) => `<a href="#${id}" data-tab="${id}" class="${i >= DAILY ? 'later' : ''}">${icon(id)}<span>${label}</span><em data-count="${id}" hidden></em></a>`;
  root.innerHTML = `<div class="shell teach"><main id="screen" tabindex="-1"></main><nav class="tabs" aria-label="Main menu"><span class="brand"><img class="logo" src="../logo.jpg" alt="" width="34" height="34">English Quest</span>
    ${PAGES.map(link).join('')}<a href="#more" data-tab="more" class="only-phone">${icon('more')}<span>More</span></a></nav></div>`;
}

function count(n) {
  const el = $('[data-count=check]');
  if (!el) return;
  el.hidden = !n;
  el.textContent = n;
}

async function open() {
  if (shown && wanted() !== shown && dirty() && settle) await settle();
  const id = wanted();
  if (shown && id !== shown && dirty() && !confirm('You have changes that are not saved. Leave this screen?')) { history.replaceState(null, '', '#' + shown); return; }
  closeSheet();
  dirty = () => false;
  settle = null;
  shown = id;
  // A fresh element each time, so answers for the old screen have nowhere to land.
  const old = $('#screen'), screen = old.cloneNode(false);
  old.replaceWith(screen);
  const page = PAGES.find(([p]) => p === id);
  document.title = (page ? page[1] : 'More') + ' · English Quest teacher';
  if (page) page[2](screen, { count, guard: (fn, finish) => { dirty = fn; settle = finish || null; } });
  else more(screen, { pages: PAGES.slice(DAILY) });
  document.querySelectorAll('.tabs [data-tab]').forEach((a) => {
    const here = a.dataset.tab === id || (a.dataset.tab === 'more' && PAGES.findIndex(([p]) => p === id) >= DAILY);
    if (here) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
  });
  scrollTo(0, 0);
}

function showLogin() {
  shown = '';
  dirty = () => false;
  closeSheet();
  document.title = 'Log in · English Quest teacher';
  root.innerHTML = `<main class="login"><img class="logo" src="../logo.jpg" alt="" width="72" height="72"><h1>Teacher login</h1><p>This side is only for the teacher.</p><div id="pretend"></div>
    <form class="card add"><label>Username<input id="user" autocomplete="username" autocapitalize="none" spellcheck="false" required></label><label>Password<input id="pass" type="password" autocomplete="current-password" required></label><p class="error" role="alert"></p><button class="btn">Log in</button></form>
    <p class="note"><a class="link" href="../student/">I am a student</a></p></main>`;
  const error = $('.error', root);
  const go = async (username, password) => {
    error.textContent = '';
    try {
      const res = await busy($('form .btn', root), 'Checking', () => send({ action: 'checkLogin', username, password }, 20000));
      if (!res.ok) { error.textContent = 'Wrong username or password. After 10 wrong tries it locks for 5 minutes.'; return; }
      enter(username, res.token);
      start();
    } catch (e) { error.textContent = e instanceof NetworkError ? say(e) : 'It did not work. Please try again.'; }
  };
  $('form', root).addEventListener('submit', (e) => { e.preventDefault(); go($('#user').value.trim(), $('#pass').value); });
  // Only on the owner's test copy: enter with one tap.
  if (isTest) fetch('/test-teacher.json').then((r) => r.json()).then((t) => {
    const box = $('#pretend', root);
    box.innerHTML = `<section class="group"><h2>Test copy: tap to enter</h2><div class="card"><button type="button" class="row"><span class="row-text"><b>${esc(t.label)}</b><small>${esc(t.about)}</small></span>${icon('next')}</button></div></section>`;
    $('button', box).addEventListener('click', () => go(t.username, t.password));
  }).catch(() => {});
}

// The number on "Check work" shows on every screen, so it is counted once at the start too.
async function countWaiting() {
  try { count(groupWork((await call('getTaskSubmissions')).submissions).filter((g) => g.status === 'wait').length); } catch { /* the screen itself says what went wrong */ }
}

function start() { frame(); open(); if (shown !== 'check') countWaiting(); }

addEventListener('hashchange', () => { if (loggedIn() && wanted() !== shown) open(); });
addEventListener('beforeunload', (e) => { if (dirty()) e.preventDefault(); });
whenOut(() => { showLogin(); toast('You are logged out.'); });
setupSheet();
if (loggedIn()) start(); else showLogin();
