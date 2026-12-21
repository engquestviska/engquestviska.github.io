// Students: the whole class in one list, one student in a sheet, and their logins with printed slips.
import { level, niceDate, placeFiles } from '../../student/js/logic.js';
import { $, busy, closeSheet, empty, esc, icon, openSheet, row, toast, value } from '../../student/js/ui.js';
import { bundle, call, classLabel, classOptions, classPicker, currentClass, fill, gradeOf, head, onClass, say, sure } from './common.js';
import { SORTS, classRows } from './logic.js';

let sort = 'no';

export function students(root) {
  let rows = [], d = {};
  root.innerHTML = head('Students', '', '<button type="button" class="btn quiet" data-list>Add a student</button><button type="button" class="btn quiet" data-logins>Student logins</button>' + classPicker()) +
    `<label class="sorter">Sort by<select id="sort">${[['no', 'Number'], ['score', 'Best score'], ['xp', 'Most points'], ['help', 'Needs help first']].map(([v, l]) => `<option value="${v}"${v === sort ? ' selected' : ''}>${l}</option>`).join('')}</select></label><div id="box"></div>`;
  const box = $('#box', root);

  const load = () => {
    const className = currentClass();
    return fill(box, async () => {
      const [[studentsRes, classData, tasks, xp, final, words, ...files], strikes] = await Promise.all([
        bundle([...['getStudents', 'getClassData', 'getAllTasks', 'getAllActiveness', 'getFinalScores', 'getClassVocabulary'].map((action) => ({ action, className })),
          ...[1, 2, 3].map((n) => ({ action: 'getMaterials', grade: gradeOf(className), chapter: 'assign' + n }))]),
        call('getAllStrikes', { className })]);
      const openTasks = files.flatMap((f, c) => placeFiles(f.materials || []).slots.map((x, i) => (x ? `C${c + 1}T${i + 1}` : ''))).filter(Boolean);
      return { students: studentsRes, classData, tasks, xp, final, words, strikes, openTasks };
    }, (r) => { d = r; rows = classRows(d); draw(); });
  };

  function draw() {
    const list = rows.slice().sort(SORTS[sort]);
    box.innerHTML = list.length ? `<div class="card sheetwrap"><table class="grid people"><thead><tr><th scope="col" class="n">No</th><th scope="col" class="who">Name</th><th scope="col">Score</th><th scope="col">Missing tasks</th><th scope="col">Attendance</th><th scope="col">Strikes</th><th scope="col">Level</th></tr></thead><tbody>
      ${list.map((s) => `<tr><td class="n">${s.no}</td><th scope="row" class="who"><button type="button" data-no="${s.no}">${esc(s.name)}</button></th><td class="${s.exam && s.score < 75 ? 'low' : ''}">${s.score}</td><td>${s.missing.length || ''}</td><td class="${s.attendance !== null && s.attendance < 80 ? 'low' : ''}">${s.attendance === null ? '' : s.attendance + '%'}</td><td class="${s.strikes ? 'low' : ''}">${s.strikes || ''}</td><td>${level(s.xp).level}</td></tr>`).join('')}</tbody></table></div><p class="note">Tap a name to see one student. Red means attendance below 80%, a strike, or a score below 75 after the exam.</p>`
      : `<div class="card">${empty('No students in this class', 'Pick another class.')}</div>`;
  }

  // ---------- one student ----------
  function one(no) {
    const s = rows.find((x) => String(x.no) === String(no));
    if (!s) return;
    const className = currentClass(), find = (res) => ((res && res.students) || []).find((x) => String(x.no) === String(no));
    const done = (find(d.tasks) || { tasks: {} }).tasks, strikes = (find(d.strikes) || { strikes: [] }).strikes, words = (find(d.words) || { words: [] }).words;
    const body = openSheet(s.name, `<p class="note top">${classLabel(className)}, number ${s.no}</p>
      <div class="card">${row({ title: 'Score now', end: value(s.score === '' ? 'None' : s.score) })}${row({ title: 'Attendance', end: value(s.attendance === null ? 'None' : s.attendance + '%') })}${row({ title: 'Level ' + level(s.xp).level, end: value(s.xp + ' points') })}</div>
      <h3>Tasks</h3><p class="note top">Tick a task if the student gave it on paper.</p>
      <div class="card ticks">${[1, 2, 3].map((c) => `<div class="row"><span class="row-text"><b>Chapter ${c}</b></span>${[1, 2, 3].map((t) => `<label class="tick"><input type="checkbox" data-task="C${c}T${t}" ${done[`C${c}T${t}`] ? 'checked' : ''}><span>Task ${t}</span></label>`).join('')}</div>`).join('')}</div>
      <h3>Strikes: ${strikes.length} of 3</h3>
      <div class="card">${strikes.length ? strikes.map((k) => row({ title: k.reason || 'No reason written', sub: niceDate(k.date) })).join('') : empty('No strikes', 'This student has no warnings.')}</div>
      <form class="inline"><label class="sr" for="why">Reason</label><input id="why" maxlength="120" placeholder="Reason for a strike"><button class="btn quiet">Give a strike</button></form>
      ${strikes.length ? '<button type="button" class="link danger" data-unstrike>Remove the newest strike</button>' : ''}
      <p class="error" role="alert"></p>
      <h3>Words: ${words.length}</h3>
      <div class="card">${words.length ? words.slice().reverse().map((w) => `<div class="row"><span class="row-text"><b>${esc(w.english)}</b><small>${esc(w.indonesian)}</small></span><button type="button" class="link danger" data-word="${esc(w.english)}">Delete</button></div>`).join('') : empty('No words yet', 'This student has not added any words.')}</div>
      <h3>Class list</h3>
      <form class="inline" data-rename><label>Name<input id="newName" maxlength="80" value="${esc(s.name)}" required></label><button class="btn quiet">Save name</button></form>
      <form class="inline" data-move><label>Move to another class<select id="toClass"><option value="">Pick a class</option>${classOptions('')}</select></label><button class="btn quiet">Move</button></form>
      <p class="note">Scores, words and password move too. The username changes to the new class.</p>
      <button type="button" class="link danger" data-leave>This student left the school</button>
      <p class="error" role="alert" data-list-error></p>`);
    const listError = $('[data-list-error]', body);
    $('[data-rename]', body).addEventListener('submit', async (e) => {
      e.preventDefault();
      listError.textContent = '';
      try { const r = await busy($('[data-rename] .btn', body), 'Saving', () => call('renameStudent', { className, studentNo: s.no, name: $('#newName').value })); await load(); $('#sheetTitle').textContent = r.name; toast('Name saved.'); } catch (err) { listError.textContent = say(err); }
    });
    $('[data-move]', body).addEventListener('submit', async (e) => {
      e.preventDefault();
      const toClass = $('#toClass').value, b = $('[data-move] .btn', body);
      if (!toClass || toClass === className) { listError.textContent = 'Pick another class first.'; return; }
      if (!sure(b, 'Tap again to move')) return;
      try { placed(s.name, await busy(b, 'Moving', () => call('moveStudent', { className, studentNo: s.no, toClass }))); load(); } catch (err) { listError.textContent = say(err); }
    });
    const error = $('.error', body);
    const again = async (text) => { toast(text); await load(); if ($('#sheet').open) one(no); };

    body.addEventListener('change', async (e) => {
      const t = e.target.dataset.task;
      if (!t) return;
      const on = e.target.checked;
      e.target.disabled = true;
      try { await call('saveTaskStatus', { className, studentNo: s.no, tasks: JSON.stringify({ [t]: on }) }); done[t] = on; rows = classRows(d); draw(); toast(on ? 'Task ticked.' : 'Tick removed.'); }
      catch (err) { e.target.checked = !on; error.textContent = say(err); }
      e.target.disabled = false;
    });
    $('#why').form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const reason = $('#why').value.trim();
      if (!reason) { error.textContent = 'Write the reason first.'; return; }
      try { await busy($('.btn', $('#why').form), 'Saving', () => call('addStrike', { className, studentNo: s.no, reason })); await again('Strike given.'); } catch (err) { error.textContent = say(err); }
    });
    body.addEventListener('click', async (e) => {
      const b = e.target.closest('button');
      if (!b) return;
      try {
        if ('unstrike' in b.dataset && sure(b, 'Tap again to remove')) { await call('removeStrike', { className, studentNo: s.no }); await again('Strike removed.'); }
        else if (b.dataset.word && sure(b, 'Tap again')) { await call('removeVocabulary', { className, studentNo: s.no, english: b.dataset.word }); await again('Word deleted. The 2 points are taken back.'); }
        else if ('leave' in b.dataset && sure(b, 'Tap again if the student left')) { await call('removeStudent', { className, studentNo: s.no }); closeSheet(); toast(s.name + ' is off the list. Nothing is deleted.'); load(); }
      } catch (err) { error.textContent = say(err); }
    });
  }

  // ---------- class list ----------
  function placed(name, r) {
    openSheet(name, `<div class="card pad"><p><b>${classLabel(r.className)}, number ${r.studentNo}</b></p>${r.username ? `<p>The username is now <b>${esc(r.username)}</b>. The password is the same. Tell the student.</p>` : `<p>This student has no login yet. Open ${classLabel(r.className)}, then Student logins, to make one.</p>`}</div>`);
  }

  async function classList() {
    const className = currentClass();
    const body = openSheet('Add a student to ' + classLabel(className), `<form class="inline"><label>Full name<input id="addName" maxlength="80" required></label><button class="btn">Add</button></form>
      <p class="note">The student gets the next number in the class. The other numbers stay the same. After that, make a login in Student logins.</p><p class="error" role="alert"></p><div id="left"></div>`);
    const error = $('.error', body), left = $('#left', body);
    const show = async () => {
      try {
        const r = await call('getLeftStudents', { className });
        left.innerHTML = r.students.length ? `<h3>Left this class</h3><div class="card">${r.students.map((x) => `<div class="row"><span class="row-text"><b>${esc(x.name)}</b></span><button type="button" class="link" data-back="${x.no}">Bring back</button></div>`).join('')}</div>` : '';
      } catch (err) { error.textContent = say(err); }
    };
    $('form', body).addEventListener('submit', async (e) => {
      e.preventDefault();
      error.textContent = '';
      try { const r = await busy($('form .btn', body), 'Adding', () => call('addStudent', { className, name: $('#addName').value })); $('#addName').value = ''; toast(`${r.name} is number ${r.studentNo}. Make a login in Student logins.`); load(); } catch (err) { error.textContent = say(err); }
    });
    left.addEventListener('click', async (e) => {
      const b = e.target.closest('[data-back]');
      if (!b || !sure(b, 'Tap again')) return;
      try { placed(b.closest('.row').querySelector('b').textContent, await call('returnStudent', { className, studentNo: b.dataset.back })); load(); } catch (err) { error.textContent = say(err); }
    });
    show();
  }

  // ---------- logins ----------
  const STATE = (a) => (!a.hasAccount ? ['No login', 'wait'] : a.disabled ? ['Turned off', 'back'] : a.locked ? ['Locked 15 minutes', 'back'] : a.mustChange ? ['Not used yet', 'todo'] : ['Active', 'done']);

  async function logins() {
    const className = currentClass();
    const body = openSheet('Student logins, ' + classLabel(className), '<div id="lbox"></div>');
    const lbox = $('#lbox', body);
    fill(lbox, () => call('getStudentAccounts', { className }), (r) => {
      const none = r.students.filter((a) => !a.hasAccount).length;
      lbox.innerHTML = (none ? `<div class="card pad"><h3>${none === r.students.length ? 'This class has no logins yet' : none + ' students have no login'}</h3><p>I make a username and a starter password for each student. You print the slips and give them out.</p><button type="button" class="btn wide" data-make>Make ${none} ${none === 1 ? 'login' : 'logins'}</button></div>` : '') +
        `<p class="error" role="alert"></p><div class="card">${r.students.map((a) => { const [t, c] = STATE(a); return `<div class="row login-row"><span class="num">${a.no}</span><span class="row-text"><b>${esc(a.name)}</b><small>${esc(a.username)}</small></span><span class="chip ${c}">${t}</span>${a.hasAccount ? `<span class="acts"><button type="button" class="link" data-reset="${a.no}">New password</button><button type="button" class="link ${a.disabled ? '' : 'danger'}" data-off="${a.no}" data-to="${a.disabled ? 'false' : 'true'}">${a.disabled ? 'Turn on' : 'Turn off'}</button></span>` : ''}</div>`; }).join('')}</div>`;
      const error = $('.error', lbox);
      lbox.onclick = async (e) => {
        const b = e.target.closest('button');
        if (!b) return;
        error.textContent = '';
        try {
          if ('make' in b.dataset) { const res = await busy(b, 'Making logins. This can take a minute', () => call('createStudentAccounts', { className })); slips(className, res.created); }
          else if (b.dataset.reset && sure(b, 'Tap again')) { const res = await busy(b, 'Wait', () => call('resetStudentPassword', { className, studentNo: b.dataset.reset })); slips(className, [res]); }
          else if (b.dataset.off && sure(b, 'Tap again')) { await call('setStudentAccountDisabled', { className, studentNo: b.dataset.off, disabled: b.dataset.to }); toast(b.dataset.to === 'true' ? 'Login turned off.' : 'Login turned on.'); logins(); }
        } catch (err) { error.textContent = say(err); }
      };
    });
  }

  // Starter passwords are shown this one time only; the server keeps them scrambled.
  function slips(className, list) {
    const site = new URL('../student/', location.href).href.replace(/^https?:\/\//, '');
    const html = list.map((s) => `<div class="slip"><b>${esc(s.name)}</b><span>${classLabel(className)}, number ${s.studentNo}</span><dl><dt>Website</dt><dd>${esc(site)}</dd><dt>Username</dt><dd>${esc(s.username)}</dd><dt>Password</dt><dd>${esc(s.password)}</dd></dl><small>You will make your own password the first time.</small></div>`).join('');
    let printed = false;
    const body = openSheet(list.length === 1 ? 'New password' : list.length + ' login slips', `<div class="card pad"><p><b>Print or save these now.</b> For safety, the passwords are shown only this one time. If one gets lost, you can make a new password.</p><button type="button" class="btn wide" data-print>${icon('print')}Print</button></div><div class="slips">${html}</div>`,
      { closed: () => { $('#print').innerHTML = ''; logins(); } });
    $('#print').innerHTML = `<div class="slips">${html}</div>`;
    $('[data-print]', body).addEventListener('click', () => { printed = true; print(); });
    const d_ = $('#sheet');
    const hold = (e) => { if (!body.isConnected) { d_.removeEventListener('cancel', hold); return; } if (!printed && list.length > 1 && !confirm('You have not printed the slips. Close them anyway?')) e.preventDefault(); };
    d_.addEventListener('cancel', hold);
  }

  root.addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; if (b.dataset.no) one(b.dataset.no); else if ('logins' in b.dataset) logins(); else if ('list' in b.dataset) classList(); });
  $('#sort', root).addEventListener('change', (e) => { sort = e.target.value; if (rows.length) draw(); });
  onClass(root, () => { closeSheet(); load(); });
  load();
}
