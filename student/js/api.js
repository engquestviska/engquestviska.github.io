// Talks to the EngQuest server and remembers the login on this phone.

// A copy running on a laptop must never touch real students, so it only talks to its own test server.
const LOCAL = ['localhost', '127.0.0.1', '[::1]'].includes(location.hostname);
export const isTest = LOCAL;
const URL_ = LOCAL ? '/exec' : 'https://engquest-api.engquestviska.workers.dev/exec';

const SESSION = 'eqs_session';
const CACHE = 'eqs_cache_';

export class NetworkError extends Error {}

const read = (k) => { try { return JSON.parse(localStorage.getItem(k)); } catch { return null; } };
const write = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* storage full or blocked: the site still works, it just loads fresh */ } };

let session = read(SESSION);
let onLoggedOut = () => {};
export const me = () => (session ? session.student : null);
export const whenLoggedOut = (fn) => { onLoggedOut = fn; };

export function startSession(token, student) {
  session = { token, student };
  write(SESSION, session);
}
export function endSession() {
  session = null;
  try {
    Object.keys(localStorage).filter((k) => k === SESSION || k.startsWith(CACHE)).forEach((k) => localStorage.removeItem(k));
  } catch { /* nothing saved */ }
}

const cacheKey = () => CACHE + me().className + '_' + me().studentNo;
export const savedData = () => read(cacheKey());
export const saveData = (d) => write(cacheKey(), d);

export async function send(body, timeout) {
  const stop = new AbortController();
  const timer = setTimeout(() => stop.abort(), timeout);
  try {
    const res = await fetch(URL_, {
      method: 'POST',
      // text/plain needs no extra permission round trip before the real request.
      headers: { 'Content-Type': 'text/plain;charset=utf-8' },
      body: JSON.stringify(body),
      signal: stop.signal,
    });
    return await res.json();
  } catch {
    throw new NetworkError('No connection');
  } finally {
    clearTimeout(timer);
  }
}

const pause = (ms) => new Promise((r) => setTimeout(r, ms));

// Calls that only read, or that carry a one-time id, are safe to send again after a dropped connection.
export async function call(action, params = {}, { timeout = 20000 } = {}) {
  const body = { action, ...params };
  if (session) Object.assign(body, { token: session.token, className: me().className, studentNo: me().studentNo }, params);
  const tries = /^get|^batch$/.test(action) || body.rid ? 3 : 1;
  for (let i = 1; ; i++) {
    let res;
    try { res = await send(body, timeout); }
    catch (e) { if (i >= tries) throw e; await pause(600 * i); continue; }
    if (res && res.retry && i < 8) { await pause(2000); continue; }
    if (res && res.needLogin && session) { endSession(); onLoggedOut(); }
    return res;
  }
}

// Several reads in one trip. An older server that refuses one inside a bundle is asked for it alone.
export async function bundle(calls) {
  const who = { className: me().className, studentNo: me().studentNo };
  const res = await call('batch', { calls: JSON.stringify(calls.map((c) => ({ ...who, ...c }))) });
  const list = (res && res.results) || [];
  // The answers come back one by one, so an ended login is inside them, not around them.
  if (session && list.some((r) => r && r.needLogin)) { endSession(); onLoggedOut(); return []; }
  return Promise.all(calls.map((c, i) => {
    const r = list[i];
    if (r && !/^Not allowed in batch/.test(r.error || '')) return r;
    const { action, ...rest } = c;
    return call(action, rest);
  }));
}

export const login = (username, password) => send({ action: 'studentLogin', username, password }, 20000);
export const changePassword = (username, password, newPassword) =>
  send({ action: 'studentChangePassword', username, password, newPassword }, 20000);
export const usernameOf = (s) => s.className + '-' + String(s.studentNo).padStart(2, '0');
