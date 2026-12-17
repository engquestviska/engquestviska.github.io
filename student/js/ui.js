// Small building blocks shared by every screen.

export const $ = (sel, root = document) => root.querySelector(sel);
export const esc = (v) => String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export const icon = (name) => `<svg class="i" aria-hidden="true"><use href="#i-${name}"/></svg>`;

const STATUS = { todo: ['To do', 'todo'], back: ['Sent back', 'back'], wait: ['Sent', 'wait'], done: ['Done', 'done'] };
export const chip = (status) => `<span class="chip ${STATUS[status][1]}">${STATUS[status][0]}</span>`;

// One line in a white group. With `act` the whole line is a button.
export function row({ title, sub = '', end = '', act = '', data = '' }) {
  const inner = `<span class="row-text"><b>${esc(title)}</b>${sub ? `<small>${esc(sub)}</small>` : ''}</span>${end}`;
  return act
    ? `<button type="button" class="row" data-act="${act}" ${data}>${inner}${icon('next')}</button>`
    : `<div class="row">${inner}</div>`;
}
export const group = (html, title = '', note = '') =>
  `<section class="group">${title ? `<h2>${esc(title)}</h2>` : ''}<div class="card">${html}</div>${note ? `<p class="note">${esc(note)}</p>` : ''}</section>`;
export const empty = (title, text) => `<div class="empty"><b>${esc(title)}</b><p>${esc(text)}</p></div>`;
export const value = (v) => `<span class="value">${esc(v)}</span>`;

export const segments = (name, options, current) =>
  `<div class="seg" role="group" aria-label="${esc(name)}">${options.map(([id, label]) =>
    `<button type="button" data-act="${esc(name)}" data-id="${esc(id)}" aria-pressed="${String(id) === String(current)}">${esc(label)}</button>`).join('')}</div>`;

export const skeleton = () => '<div class="card wait-card" role="status"><span class="sr">Loading</span><i></i><i></i><i></i></div>';

// ---- sheets: <dialog> gives Escape, focus trapping and the dimmed page for free ----
const dialog = () => $('#sheet');
let onClose = null;

export function openSheet(title, html, { closed, tall = false } = {}) {
  const d = dialog();
  if (d.open) { onClose = null; d.close(); }
  onClose = closed || null;
  d.className = tall ? 'tall' : '';
  d.innerHTML = `<header><h2 id="sheetTitle">${esc(title)}</h2><button type="button" class="close" data-close aria-label="Close">${icon('close')}</button></header><div class="sheet-body">${html}</div>`;
  d.showModal();
  return $('.sheet-body', d);
}
export const closeSheet = () => { if (dialog().open) { dialog().close(); tidy(); } };
// Runs once per closed sheet, whether it was closed by us, by Escape or by the phone's back button.
function tidy() {
  const d = dialog(), f = onClose;
  if (d.open) return; // a late signal from the sheet before this one
  onClose = null;
  d.innerHTML = '';
  if (f) f();
}

export function setupSheet() {
  const d = dialog();
  d.addEventListener('click', (e) => {
    // A tap on the dimmed page lands on the dialog itself, outside its box.
    const b = d.getBoundingClientRect();
    const outside = e.target === d && (e.clientY < b.top || e.clientY > b.bottom || e.clientX < b.left || e.clientX > b.right);
    if (e.target.closest('[data-close]') || outside) d.dispatchEvent(new Event('cancel', { cancelable: true })) && closeSheet();
  });
  d.addEventListener('close', tidy);
}

let toastTimer;
export function toast(text) {
  const t = $('#toast');
  t.textContent = text;
  // As a popover it sits above an open sheet. Older phones show it as a normal box.
  if (t.showPopover) { if (t.matches(':popover-open')) t.hidePopover(); t.showPopover(); }
  t.classList.add('on');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('on'), 3200);
}

export const NO_NET = 'No internet connection. Check your signal and try again.';
// Some XL numbers cannot reach the server without this phone setting.
export const NO_NET_LOGIN = 'Cannot connect. Check your internet. On XL, open your phone settings, find Private DNS, and type one.one.one.one';

// Runs a save with its button switched off, and puts the button back if it fails.
export async function busy(button, label, work) {
  const old = button.innerHTML;
  button.disabled = true;
  button.textContent = label;
  try { return await work(); }
  finally { if (button.isConnected) { button.disabled = false; button.innerHTML = old; } }
}
