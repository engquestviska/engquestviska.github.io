// XP: choose the reason once, then tap every student who earned it.
import { level } from '../../student/js/logic.js';
import { $, busy, closeSheet, empty, esc, openSheet, toast } from '../../student/js/ui.js';
import { call, classPicker, currentClass, fill, head, onClass, say, sure } from './common.js';

const BUILT_IN = [['Answering', 5, 'Answering'], ['Presenting', 20, 'Presenting'], ['Doing Task', 20, 'DoingTask'], ['Helping Hand', 20, 'HelpingHand'], ['Quiz', 10, 'Quiz']];
let chosen = 'Answering';

export function xp(root) {
  let data;
  root.innerHTML = head('XP', 'Choose a reason, then tap the students.', classPicker()) + '<div id="box"></div>';
  const box = $('#box', root);

  const reasons = () => BUILT_IN.map(([name, points, field]) => ({ name, points, field })).concat((data.categories || []).map((c) => ({ name: c.name, points: c.points, own: true })));
  const reason = () => reasons().find((r) => r.name === chosen) || reasons()[0];
  const times = (s, r) => (r.own ? (s.CustomAwards.find((a) => a.reason === r.name && a.points === r.points) || { count: 0 }).count : s[r.field]);
  const line = (s) => {
    const r = reason(), n = times(s, r);
    return `<span class="num">${s.no}</span><span class="row-text"><b>${esc(s.name)}</b><small>Level ${level(s.Total).level}, ${s.Total} points</small></span>
      <div class="give"><button type="button" class="round" data-give="-1" data-no="${s.no}" ${n ? '' : 'disabled'} aria-label="Take back ${r.points} points from ${esc(s.name)}">&minus;</button><span class="times" aria-label="${n} times">${n}</span><button type="button" class="round plus" data-give="1" data-no="${s.no}" aria-label="Give ${r.points} points to ${esc(s.name)}">+${r.points}</button></div>`;
  };

  const load = () => fill(box, () => call('getAllActiveness', { className: currentClass() }), (d) => { data = d; draw(); });
  function draw() {
    const now = reason();
    box.innerHTML = `<div class="reasons" role="group" aria-label="Reason">${reasons().map((r) => `<button type="button" data-reason="${esc(r.name)}" aria-pressed="${r === now || r.name === now.name}">${esc(r.name)} <span>${r.points}</span></button>`).join('')}<button type="button" class="new" data-new>New reason</button></div>
      ${now.own ? `<p class="note">You made this reason. <button type="button" class="link danger" data-drop>Delete it</button></p>` : ''}
      <div class="card">${data.students.length ? data.students.map((s) => `<div class="row" data-row="${s.no}">${line(s)}</div>`).join('') : empty('No students in this class', 'Pick another class.')}</div>
      <p class="note">The number between the buttons is how many times the student got this.</p>`;
  }

  async function give(b) {
    const s = data.students.find((x) => String(x.no) === b.dataset.no), r = reason(), delta = Number(b.dataset.give), className = currentClass();
    const apply = (d) => {
      s.Total += d * r.points;
      if (r.own) { let a = s.CustomAwards.find((x) => x.reason === r.name && x.points === r.points); if (!a) s.CustomAwards.push(a = { reason: r.name, points: r.points, count: 0 }); a.count += d; }
      else s[r.field] += d;
      const el = box.querySelector(`[data-row="${s.no}"]`);
      if (el && className === currentClass()) { const f = el.contains(document.activeElement) && document.activeElement.dataset.give; el.innerHTML = line(s); if (f) { const t = el.querySelector(`[data-give="${f}"]:not(:disabled)`); if (t) t.focus(); } }
    };
    const before = level(s.Total).level;
    apply(delta); // shown at once; put back below if the server says no
    try {
      if (r.own) await call('awardXp', { className, studentNo: s.no, points: r.points, reason: r.name, delta });
      else await call('incrementActiveness', { className, studentNo: s.no, column: r.name, delta });
      if (level(s.Total).level > before) toast(`${s.name} is now level ${level(s.Total).level}.`);
    } catch (e) { apply(-delta); toast(`${s.name}: ${say(e)}`); }
  }

  function add() {
    const body = openSheet('New reason', `<form class="add"><label>Reason<input id="rName" maxlength="40" required placeholder="Like: Group leader"></label><label>Points each time<input id="rPoints" inputmode="numeric" maxlength="4" required placeholder="1 to 1000"></label><p class="error" role="alert"></p><button class="btn wide">Add reason</button></form>`);
    $('form', body).addEventListener('submit', async (e) => {
      e.preventDefault();
      const name = $('#rName').value.trim(), points = Number($('#rPoints').value), error = $('.error', body);
      if (!name || !Number.isInteger(points) || points < 1 || points > 1000) { error.textContent = 'Write a reason, and a whole number from 1 to 1000.'; return; }
      if (reasons().some((r) => r.name.toLowerCase() === name.toLowerCase())) { error.textContent = 'You already have this reason.'; return; }
      try { await busy($('.btn', body), 'Adding', () => call('saveXpCategory', { name, points })); } catch (err) { error.textContent = say(err); return; }
      data.categories = (data.categories || []).concat({ name, points });
      chosen = name;
      closeSheet();
      draw();
    });
  }

  box.addEventListener('click', async (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    if (b.dataset.give) give(b);
    else if (b.dataset.reason) { chosen = b.dataset.reason; draw(); box.querySelector('[data-reason][aria-pressed=true]').focus(); }
    else if ('new' in b.dataset) add();
    else if ('drop' in b.dataset && sure(b, 'Tap again to delete')) {
      const name = reason().name;
      try { await call('deleteXpCategory', { name }); } catch (err) { toast(say(err)); return; }
      data.categories = data.categories.filter((c) => c.name !== name);
      chosen = 'Answering';
      draw();
      toast('Reason deleted. Students keep the points they got.');
    }
  });
  onClass(root, load);
  load();
}
