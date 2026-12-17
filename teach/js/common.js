// What every teacher screen shares: the login, calls to the server, the class picker and loading states.
import { NetworkError, send } from '../../student/js/api.js';
import { classLabel, gradeOf } from '../../student/js/logic.js';
import { $, NO_NET, esc, skeleton } from '../../student/js/ui.js';
import { CLASSES } from './logic.js';

const SESSION = 'eqt_session', CLASS = 'eqt_class';
const read = (k) => { try { return localStorage.getItem(k) || ''; } catch { return ''; } };
const write = (k, v) => { try { if (v) localStorage.setItem(k, v); else localStorage.removeItem(k); } catch { /* not remembered, still works */ } };

let login = null;
try { login = JSON.parse(read(SESSION) || 'null'); } catch { /* start logged out */ }
let onOut = () => {};
export const whenOut = (fn) => { onOut = fn; };
export const loggedIn = () => !!login;
export const teacherName = () => (login ? login.username : '');
// Only the signed token is kept, never the password.
export function enter(username, token) { login = { username, password: token }; write(SESSION, JSON.stringify(login)); }
export function leave() { login = null; write(SESSION, ''); onOut(); }

export class Refused extends Error {}
const pause = (ms) => new Promise((r) => setTimeout(r, ms));

// Every save carries a one-time id, so sending it again after a lost connection cannot save it twice.
export async function call(action, params = {}) {
  const body = { action, ...login, ...params };
  if (!/^(get|batch)/.test(action)) body.rid = 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);
  for (let i = 1; ; i++) {
    let res;
    try { res = await send(body, 25000); } catch (e) { if (i >= 3) throw e; await pause(600 * i); continue; }
    if (res && res.retry && i < 8) { await pause(1500); continue; }
    if (res && res.error === 'Unauthorized' && login && params.password === undefined) { leave(); throw new Refused('Please log in again.'); }
    if (!res || res.error || res.success === false) throw Object.assign(new Refused((res && res.error) || 'It did not work. Please try again.'), { res });
    return res;
  }
}
export async function bundle(calls) {
  const res = await call('batch', { calls: JSON.stringify(calls.map((c) => ({ ...login, ...c }))) });
  return Promise.all(calls.map((c, i) => {
    const r = res.results[i];
    if (r && !r.error) return r;
    const { action, ...rest } = c;
    return call(action, rest);
  }));
}
export const say = (e) => (e instanceof NetworkError ? NO_NET : e.message || 'It did not work. Please try again.');

// ---- the class you are working with is the same on every screen ----
export const currentClass = () => (CLASSES.includes(read(CLASS)) ? read(CLASS) : CLASSES[0]);
export const currentGrade = () => gradeOf(currentClass());
export const classOptions = (current) => ['10', '11'].map((g) => `<optgroup label="Grade ${g}">${CLASSES.filter((c) => gradeOf(c) === g)
  .map((c) => `<option value="${c}"${c === current ? ' selected' : ''}>${classLabel(c)}</option>`).join('')}</optgroup>`).join('');
export const classPicker = () => `<label class="pickclass"><span class="sr">Class</span><select data-class>${classOptions(currentClass())}</select></label>`;
export function onClass(root, fn, leaveOk = () => true) {
  $('[data-class]', root).addEventListener('change', async (e) => {
    const next = e.target.value;
    // Nothing may read the new class before the old one is finished with.
    if (!(await leaveOk())) { e.target.value = currentClass(); return; }
    write(CLASS, next);
    fn();
  });
}

export const head = (title, sub = '', tools = '') => `<div class="title head"><div><h1>${esc(title)}</h1>${sub ? `<p>${esc(sub)}</p>` : ''}</div>${tools ? `<div class="tools">${tools}</div>` : ''}</div>`;

// Shows "loading", then the result, or the reason with a way to try again. Ignores answers that arrive
// after the teacher moved on to another class or screen.
const turns = new WeakMap();
export async function fill(box, load, draw) {
  const turn = {};
  turns.set(box, turn);
  box.innerHTML = skeleton();
  const mine = () => turns.get(box) === turn && box.isConnected;
  try {
    const data = await load();
    if (mine()) draw(data);
  } catch (e) {
    if (!mine()) return;
    box.innerHTML = `<div class="card"><div class="empty"><b>Could not load this</b><p>${esc(say(e))}</p><button type="button" class="btn quiet" data-again>Try again</button></div></div>`;
    $('[data-again]', box).addEventListener('click', () => fill(box, load, draw));
  }
}

// Deleting needs a second tap on the same button.
export function sure(button, text) {
  if (button.dataset.sure) { delete button.dataset.sure; return true; }
  const old = button.textContent;
  button.dataset.sure = '1';
  button.textContent = text;
  setTimeout(() => { if (button.isConnected && button.dataset.sure) { delete button.dataset.sure; button.textContent = old; } }, 4000);
  return false;
}
export { classLabel, gradeOf };
