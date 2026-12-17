// Attendance: everyone starts as Present, so the teacher only taps who is not.
import { niceDate } from '../../student/js/logic.js';
import { $, busy, empty, esc, toast } from '../../student/js/ui.js';
import { call, classLabel, classPicker, currentClass, fill, head, onClass, say, sure } from './common.js';
import { STATUSES, todayJakarta } from './logic.js';

export function attendance(root, { guard }) {
  let data, date = todayJakarta(), marks = {}, saved = false, dirty = false;
  root.innerHTML = head('Attendance', '', classPicker()) + '<div id="box"></div>';
  const box = $('#box', root);
  guard(() => dirty);
  const leaveOk = () => !dirty || confirm('You have not saved the attendance. Leave it?');

  const load = () => fill(box, () => call('getClassData', { className: currentClass() }), (d) => { data = d; openDay(date); });

  function openDay(d) {
    date = d;
    const m = data.meetings.find((x) => x.date === d);
    saved = !!m;
    dirty = false;
    marks = Object.fromEntries(data.students.map((s) => [s.no, m ? { Permission: 'Permit' }[s.attendance['m' + m.number]] || s.attendance['m' + m.number] || '' : 'Present']));
    draw();
  }
  const summary = () => STATUSES.map((s) => [s, Object.values(marks).filter((x) => x === s).length]).filter(([s, n]) => n || s === 'Present').map(([s, n]) => `${n} ${s.toLowerCase()}`).join(', ');

  function draw() {
    if (!data.students.length) { box.innerHTML = `<div class="card">${empty('No students in this class', 'Pick another class.')}</div>`; return; }
    box.innerHTML = `<div class="side"><div>
      <div class="card day"><label>Date<input type="date" id="date" value="${date}" max="${todayJakarta()}"></label><p>${saved ? 'This meeting is already saved. You can change it.' : 'New meeting. Everyone starts as present.'}</p></div>
      <div class="card marks">${data.students.map((s) => `<div class="row mark-row"><span class="num">${s.no}</span><span class="row-text"><b id="n${s.no}">${esc(s.name)}</b></span>
        <div class="seg four" role="group" aria-labelledby="n${s.no}">${STATUSES.map((x) => `<button type="button" class="${x}" data-no="${s.no}" data-mark="${x}" aria-pressed="${marks[s.no] === x}">${x}</button>`).join('')}</div></div>`).join('')}</div>
      <div class="savebar"><p id="sum" role="status">${summary()}</p><button type="button" class="btn" data-save>${saved ? 'Save changes' : 'Save attendance'}</button></div>
      <p class="error" role="alert"></p>
      </div><div><section class="group"><h2>Past meetings</h2><div class="card">${data.meetings.length ? data.meetings.slice().reverse().map((m) => {
        const away = data.students.filter((s) => { const v = s.attendance['m' + m.number]; return v && v !== 'Present'; }).length;
        return `<button type="button" class="row" data-day="${m.date}" ${m.date === date ? 'aria-current="true"' : ''}><span class="row-text"><b>${esc(niceDate(m.date))}</b><small>${away ? away + ' not present' : 'Everyone present'}</small></span></button>`;
      }).join('') : empty('No meetings yet', 'Save the first one.')}</div></section>
      ${saved ? '<button type="button" class="btn quiet wide danger" data-remove>Delete this meeting</button>' : ''}</div></div>`;
  }

  async function save(button) {
    const className = currentClass(), day = date, sent = { ...marks };
    $('.error', box).textContent = '';
    try { await busy(button, 'Saving', () => call('saveAttendance', { className, date: day, records: JSON.stringify(Object.entries(sent).map(([no, status]) => ({ no: Number(no), status }))) })); }
    catch (e) { const el = $('.error', box); if (el) el.textContent = say(e); return; }
    dirty = false;
    toast(`${classLabel(className)} attendance saved.`);
    if (className === currentClass()) { data = await call('getClassData', { className }).catch(() => data); if (box.isConnected && !dirty) openDay(day); }
  }

  box.addEventListener('click', async (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    if (b.dataset.mark) {
      marks[b.dataset.no] = b.dataset.mark;
      dirty = true;
      b.parentElement.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', x === b));
      $('#sum', box).textContent = summary();
    } else if ('save' in b.dataset) save(b);
    else if (b.dataset.day) { if (leaveOk()) { openDay(b.dataset.day); scrollTo(0, 0); } }
    else if ('remove' in b.dataset && sure(b, 'Tap again to delete for all students')) {
      try { await busy(b, 'Deleting', () => call('removeAttendanceMeeting', { className: currentClass(), date })); } catch (err) { $('.error', box).textContent = say(err); return; }
      toast('Meeting deleted.');
      dirty = false;
      load();
    }
  });
  box.addEventListener('change', (e) => {
    if (e.target.id !== 'date') return;
    if (e.target.value && e.target.value <= todayJakarta() && leaveOk()) openDay(e.target.value); else e.target.value = date;
  });
  onClass(root, () => { dirty = false; load(); }, leaveOk);
  load();
}
