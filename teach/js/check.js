// Check work: the list on the left, the photos and the score box on the right, like a mail app.
import { niceDate } from '../../student/js/logic.js';
import { $, busy, empty, esc, openSheet, segments, toast } from '../../student/js/ui.js';
import { call, classLabel, classOptions, fill, head, say, sure } from './common.js';
import { groupWork, listWork, readScore } from './logic.js';

const photos = new Map(); // photo id -> a promise of its picture
function photo(id) {
  if (!photos.has(id)) {
    const p = call('getSubmissionPhoto', { fileId: id }).then((r) => `data:${/^image\/[a-z+]+$/.test(r.mimeType) ? r.mimeType : 'image/jpeg'};base64,${r.dataBase64}`);
    p.catch(() => photos.delete(id));
    photos.set(id, p);
    if (photos.size > 60) photos.delete(photos.keys().next().value);
  }
  return photos.get(id);
}

let tab = 'wait', only = '';
const CHIP = { wait: ['Waiting', 'todo'], done: ['Checked', 'done'], back: ['Sent back', 'back'] };

export function check(root, { count }) {
  let items = [], open = null;
  root.innerHTML = head('Check work', '', `<label class="pickclass"><span class="sr">Show class</span><select id="only"><option value="">All classes</option>${classOptions(only)}</select></label>`) +
    `<div class="mail"><div class="mail-list"><div id="tabs"></div><div id="list"></div></div><div class="mail-view" id="view" tabindex="-1"></div></div>`;
  const list = $('#list', root), view = $('#view', root), mail = $('.mail', root);

  const load = () => fill(list, async () => {
    items = groupWork((await call('getTaskSubmissions')).submissions);
    return items;
  }, () => { draw(); if (matchMedia('(min-width:820px)').matches) show(shown()[0] || null); });
  const shown = () => listWork(items, tab, only);

  function draw() {
    const waiting = items.filter((g) => g.status === 'wait').length;
    count(waiting);
    $('#tabs', root).innerHTML = segments('worktab', [['wait', waiting ? `Waiting (${waiting})` : 'Waiting'], ['done', 'Checked']], tab);
    const rows = shown();
    list.innerHTML = rows.length
      ? `${byClass(rows.slice(0, 200)).map(([c, list]) => `<h3 class="class-head">${classLabel(c)}</h3><div class="card">${list.map((g) => `<button type="button" class="row" data-id="${g.id}" ${open && open.id === g.id ? 'aria-current="true"' : ''}><span class="row-text"><b>${esc(g.name)}</b><small>${classLabel(g.className)}. Chapter ${g.ch}, Task ${g.n}</small></span>${tab === 'done' ? `<span class="chip ${CHIP[g.status][1]}">${CHIP[g.status][0]}</span>` : `<span class="when">${esc(niceDate(g.sentAt))}</span>`}</button>`).join('')}</div>`).join('')}${rows.length > 200 ? '<p class="note">Showing the newest 200. Pick a class to see more.</p>' : ''}`
      : `<div class="card">${tab === 'wait' ? empty('Nothing to check', only ? 'This class has no waiting work.' : 'You are done. New photos will show up here.') : empty('Nothing checked yet', 'Work you check moves here.')}</div>`;
  }

  // The list is grouped by class, in the classes' own order, like the phone app.
  function byClass(rows) {
    const groups = new Map();
    for (const g of rows) { if (!groups.has(g.className)) groups.set(g.className, []); groups.get(g.className).push(g); }
    return [...groups].sort(([a], [b]) => a.localeCompare(b, 'en', { numeric: true }));
  }

  async function show(g) {
    open = g;
    mail.classList.toggle('open', !!g);
    draw();
    if (!g) { view.innerHTML = `<div class="card">${empty('No work open', 'Tap a student to see their photos.')}</div>`; return; }
    view.innerHTML = `<div class="view-top"><button type="button" class="link only-phone" data-back>Back to the list</button>
      <h2>${esc(g.name)}</h2><p>${classLabel(g.className)}, number ${g.studentNo}. Chapter ${g.ch}, Task ${g.n}. Sent ${esc(niceDate(g.sentAt).replace(/^(Today|Yesterday)$/, (c) => c.toLowerCase()))}.</p></div>
      <div class="pages">${g.photos.map((id, i) => `<figure data-photo="${id}"><button type="button" class="page" aria-label="Make photo ${i + 1} bigger"><span>Loading photo</span></button><button type="button" class="link" data-turn>Turn the photo</button></figure>`).join('')}</div>
      <form class="judge"><label>Score<input id="mark" inputmode="decimal" autocomplete="off" maxlength="5" placeholder="0-100"></label>
      <button class="btn">${g.status === 'wait' ? 'Approve' : 'Save again'}</button><button type="button" class="btn danger" data-no>Send back</button><p class="error" role="alert"></p></form>`;
    if (!matchMedia('(min-width:820px)').matches) scrollTo(0, 0);
    g.photos.forEach((id) => photo(id).then((src) => {
      const b = view.querySelector(`[data-photo="${id}"] .page`);
      if (b) b.innerHTML = `<img src="${src}" alt="Photo of the work">`;
    }).catch(() => { const b = view.querySelector(`[data-photo="${id}"] .page`); if (b) b.textContent = 'This photo could not load.'; }));
    const mark = $('#mark', view);
    if (matchMedia('(min-width:820px)').matches) mark.focus({ preventScroll: true });
    // Work that was sent again may already have an older score.
    call('getChapterScores', { className: g.className, chapter: g.ch + 3 }).then((r) => {
      const s = r.students.find((x) => String(x.no) === String(g.studentNo));
      const old = s && s.scores['Task ' + g.n];
      if (open !== g || !mark.isConnected || mark.value || !Number(old)) return;
      // New photos need a new score, so the old one is only shown as a hint.
      if (g.status === 'wait') mark.placeholder = 'was ' + old; else { mark.value = old; mark.select(); }
    }).catch(() => {});
    // Have the next one ready, so moving on feels instant.
    const rows = shown(), next = rows[rows.findIndex((x) => x.id === g.id) + 1];
    if (next) next.photos.slice(0, 3).forEach((id) => photo(id).catch(() => {}));
  }

  async function judge(decision, button) {
    const g = open, error = $('.error', view);
    error.textContent = '';
    const score = decision === 'approved' ? readScore($('#mark', view).value) : '';
    // An empty box approves without a score (a task with nothing to mark), as in the phone app.
    if (score === null) { error.textContent = 'A score is a number from 0 to 100.'; $('#mark', view).focus(); return; }
    const rows = shown(), at = rows.findIndex((x) => x.id === g.id);
    try { await busy(button, 'Saving', () => call('checkTask', { className: g.className, studentNo: g.studentNo, taskKey: g.task, decision, score, subIds: g.photos })); }
    catch (e) {
      if (e.res && e.res.changed) { toast('The student sent new photos. Here is the new list.'); load(); return; }
      error.textContent = say(e);
      return;
    }
    const wasWaiting = g.status === 'wait';
    g.status = decision === 'approved' ? 'done' : 'back';
    toast(decision === 'approved' ? (score === '' ? `${g.name}: approved.` : `${g.name}: ${score} saved.`) : `Sent back to ${g.name}.`);
    show(wasWaiting ? shown()[at] || shown()[0] || null : g);
  }

  root.addEventListener('click', (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    if (b.dataset.act === 'worktab') { tab = b.dataset.id; open = null; draw(); show(null); }
    else if (b.dataset.id && list.contains(b)) show(items.find((g) => g.id === b.dataset.id));
    else if ('back' in b.dataset) show(null);
    else if ('no' in b.dataset) { if (sure(b, 'Tap again')) judge('rejected', b); }
    else if ('turn' in b.dataset) { const img = b.parentElement.querySelector('img'); if (img) { const t = (Number(img.dataset.t || 0) + 1) % 4; img.dataset.t = t; } }
    else if (b.classList.contains('page')) { const img = b.querySelector('img'); if (img) openSheet(open.name, `<div class="zoom"><img src="${img.src}" alt="Photo of the work"></div>`, { tall: true }); }
  });
  view.addEventListener('submit', (e) => { e.preventDefault(); judge('approved', $('.judge .btn', view)); });
  $('#only', root).addEventListener('change', (e) => { only = e.target.value; open = null; draw(); show(matchMedia('(min-width:820px)').matches ? shown()[0] || null : null); });
  view.innerHTML = `<div class="card">${empty('No work open', 'Tap a student to see their photos.')}</div>`;
  load();
}
