// The one way in: username and password, and a new password the first time.
import { NetworkError, changePassword, isTest, login, startSession } from './api.js';
import { $, NO_NET_LOGIN, busy, esc } from './ui.js';

export function explain(res) {
  if (res.error === 'Locked') {
    const min = Math.max(1, Math.ceil((Number(res.retryAt) - Date.now()) / 60000));
    return `Too many wrong tries. Try again in ${min} ${min === 1 ? 'minute' : 'minutes'}, or ask your teacher.`;
  }
  if (res.error === 'Wrong username or password') return 'Wrong username or password.' + (res.triesLeft ? ` You have ${res.triesLeft} tries left.` : '');
  return res.error || 'It did not work. Please try again.';
}

const pw = (id, label, kind) => `<label>${label}<span class="pw"><input id="${id}" type="password" autocomplete="${kind}" autocapitalize="none" maxlength="64" required><button type="button" data-show="${id}" aria-label="Show ${label.toLowerCase()}">Show</button></span></label>`;

export function showLogin(root, entered) {
  root.innerHTML = `<main class="login"><img class="logo" src="../logo.jpg" alt="" width="72" height="72"><h1>English Quest</h1><p>Use the username and password your teacher gave you.</p>
    <form class="card add"><label>Username<input id="user" autocomplete="username" autocapitalize="characters" spellcheck="false" placeholder="Like XE1-07" required></label>
    ${pw('pass', 'Password', 'current-password')}<p class="error" role="alert"></p><button class="btn">Log in</button></form>
    <p class="note">Forgot your password? Ask your teacher for a new one.</p><div id="pretend"></div></main>`;
  const form = $('form', root), error = $('.error', root);
  showButtons(root);

  async function enter(user, pass) {
    error.textContent = '';
    let res;
    try { res = await busy($('.btn', form), 'Checking', () => login(user, pass)); }
    catch (e) { error.textContent = e instanceof NetworkError ? NO_NET_LOGIN : 'It did not work. Please try again.'; return; }
    if (!res.success) { error.textContent = explain(res); return; }
    if (res.mustChange) firstPassword(root, user, pass, res.student, entered);
    else { startSession(res.token, res.student); entered(); }
  }
  form.addEventListener('submit', (e) => { e.preventDefault(); enter($('#user').value.trim(), $('#pass').value); });
  if (isTest) pretendStudents($('#pretend', root), enter);
}

function showButtons(root) {
  root.querySelectorAll('[data-show]').forEach((b) => b.addEventListener('click', () => {
    const input = $('#' + b.dataset.show), hidden = input.type === 'password';
    input.type = hidden ? 'text' : 'password';
    b.textContent = hidden ? 'Hide' : 'Show';
  }));
}

function firstPassword(root, user, old, student, entered) {
  root.innerHTML = `<main class="login"><h1>Make your own password</h1><p>You only do this once. Pick something you will remember.</p>
    <form class="card add"><input type="hidden" autocomplete="username" value="${esc(user)}">${pw('new1', 'New password', 'new-password')}${pw('new2', 'Type it again', 'new-password')}<p class="error" role="alert"></p><button class="btn">Save and continue</button></form>
    <p class="note">At least 6 letters or numbers.</p></main>`;
  showButtons(root);
  const error = $('.error', root);
  $('#new1').focus();
  $('form', root).addEventListener('submit', async (e) => {
    e.preventDefault();
    const a = $('#new1').value;
    const problem = checkNew(a, $('#new2').value, old);
    error.textContent = problem;
    if (problem) return;
    try {
      const res = await busy($('form .btn', root), 'Saving', () => changePassword(user, old, a));
      if (!res.success) { error.textContent = explain(res); return; }
      startSession(res.token, student);
      entered();
    } catch { error.textContent = NO_NET_LOGIN; }
  });
}

export function checkNew(a, b, old) {
  if (a.length < 6) return 'Use at least 6 letters or numbers.';
  if (a !== b) return 'The two passwords are not the same.';
  if (a === old) return 'Choose a password that is different from the old one.';
  return '';
}

// Only on the owner's test copy: enter as a made-up student with one tap.
async function pretendStudents(box, enter) {
  try {
    const list = await (await fetch('/test-students.json')).json();
    box.innerHTML = `<section class="group"><h2>Test copy: enter as a pretend student</h2><div class="card">${list.map((s, i) => `<button type="button" class="row" data-i="${i}"><span class="row-text"><b>${esc(s.label)}</b><small>${esc(s.about)}</small></span></button>`).join('')}</div></section>`;
    box.addEventListener('click', (e) => { const b = e.target.closest('[data-i]'); if (b) enter(list[b.dataset.i].username, list[b.dataset.i].password); });
  } catch { /* served without the test server */ }
}
