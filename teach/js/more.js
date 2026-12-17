// The small screens: the notice on every student's Home, settings, and "More" on a phone.
import { $, busy, esc, icon, toast } from '../../student/js/ui.js';
import { call, enter, fill, head, leave, say, sure, teacherName } from './common.js';

// A Map keeps "Everyone" first, so it is what a new notice starts with.
const WHO = new Map([['both', 'Everyone'], ['10', 'Grade 10'], ['11', 'Grade 11']]);

export function notice(root) {
  root.innerHTML = head('Notice', 'One message at the top of your students\' Home.') + '<div id="box"></div>';
  const box = $('#box', root);
  const load = () => fill(box, () => call('getAnnouncement'), (a) => {
    const has = a.title || a.body;
    box.innerHTML = `<div class="two"><form class="card add"><label>Title<input id="nTitle" maxlength="80" required></label><label>Message<textarea id="nBody" maxlength="600" rows="5"></textarea></label>
      <label>Who sees it<select id="nWho">${[...WHO].map(([v, l]) => `<option value="${v}">${l}</option>`).join('')}</select></label><p class="error" role="alert"></p><button class="btn">${has ? 'Replace the notice' : 'Post the notice'}</button></form>
      <section class="group"><h2>Students see this now</h2><div class="card">${has ? `<div class="words"><b>${esc(a.title)}</b><p>${esc(a.body)}</p><p class="note">${WHO.get(String(a.audience)) || 'Everyone'}</p></div><button type="button" class="link danger" data-clear>Remove the notice</button>` : '<div class="empty"><b>No notice</b><p>Students see nothing extra on their Home.</p></div>'}</div></section></div>`;
  });
  box.addEventListener('submit', async (e) => {
    e.preventDefault();
    try { await busy($('form .btn', box), 'Posting', () => call('setAnnouncement', { title: $('#nTitle').value.trim(), body: $('#nBody').value.trim(), audience: $('#nWho').value, type: 'info' })); }
    catch (err) { $('.error', box).textContent = say(err); return; }
    toast('Posted.');
    load();
  });
  box.addEventListener('click', async (e) => {
    const b = e.target.closest('[data-clear]');
    if (!b || !sure(b, 'Tap again to remove')) return;
    try { await call('clearAnnouncement'); toast('Notice removed.'); load(); } catch (err) { toast(say(err)); }
  });
  load();
}

export function settings(root) {
  root.innerHTML = head('Settings') + `<div class="two"><form class="card add"><h2>Change my password</h2><input type="hidden" autocomplete="username" value="${esc(teacherName())}">
    <label>Password now<input id="pOld" type="password" autocomplete="current-password" required></label><label>New password<input id="pNew" type="password" autocomplete="new-password" required></label><label>New password again<input id="pNew2" type="password" autocomplete="new-password" required></label>
    <p class="error" role="alert"></p><button class="btn">Save new password</button><p class="note">Your other devices will have to log in again.</p></form>
    <div><div class="card"><a class="row" href="../student/" target="_blank" rel="noopener"><span class="row-text"><b>Open the student website</b><small>See what your students see</small></span>${icon('next')}</a></div>
    <button type="button" class="btn quiet wide danger" data-out>Log out</button></div></div>`;
  $('form', root).addEventListener('submit', async (e) => {
    e.preventDefault();
    const old = $('#pOld').value, next = $('#pNew').value, error = $('.error', root);
    error.textContent = next.length < 8 ? 'Use at least 8 letters or numbers.' : next !== $('#pNew2').value ? 'The two new passwords are not the same.' : next !== next.trim() ? 'Remove the space at the start or end.' : '';
    if (error.textContent) return;
    try {
      const res = await busy($('form .btn', root), 'Saving', () => call('setTeacherPassword', { password: old, newPassword: next }));
      enter(teacherName(), res.token);
      e.target.reset();
      toast('Your new password is saved.');
    } catch (err) { error.textContent = err.message === 'Unauthorized' ? 'The password now is not right.' : say(err); }
  });
  $('[data-out]', root).addEventListener('click', (e) => { if (sure(e.currentTarget, 'Tap again to log out')) leave(); });
}

export function more(root, { pages }) {
  root.innerHTML = head('More') + `<div class="card">${pages.map(([id, label]) => `<a class="row" href="#${id}"><span class="row-text"><b>${label}</b></span>${icon('next')}</a>`).join('')}</div>`;
}
