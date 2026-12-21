// Scores: works like a small spreadsheet. A box saves by itself when you leave it.
import { $, busy, empty, esc, segments, toast } from '../../student/js/ui.js';
import { bundle, call, classLabel, classPicker, currentClass, fill, head, onClass, say } from './common.js';
import { CLASSES, COLUMNS, chapterScore, placePaste, readPaste, readScore, reportRows, todayJakarta } from './logic.js';
import { workbook } from './xlsx.js';

let page = '1';

export function scores(root, { guard }) {
  let rows = [], cols = [], exam = 'Exam';
  const waiting = new Map(); // "row,col" -> value not yet on the server
  let timer = null, saving = false;
  root.innerHTML = head('Scores', '', '<button type="button" class="btn quiet" data-excel>Download Excel</button>' + classPicker()) + '<div id="tabs"></div><p class="status-line" id="state" role="status"></p><div id="box"></div>';
  const box = $('#box', root), state = $('#state', root);
  guard(() => waiting.size > 0 || saving, () => done());
  const tabs = () => { $('#tabs', root).innerHTML = segments('page', [['1', 'Chapter 1'], ['2', 'Chapter 2'], ['3', 'Chapter 3'], ['final', 'Final']], page); };
  const tell = (text, bad) => { state.textContent = text; state.classList.toggle('bad', !!bad); };
  const READY = 'Type a score and press Enter. You can also paste a column from Excel.';

  const load = () => {
    tabs();
    tell(READY);
    const className = currentClass();
    return fill(box, () => (page === 'final'
      ? bundle([{ action: 'getFinalScores', className }, { action: 'getSemester' }])
      : call('getChapterScores', { className, chapter: Number(page) + 3 })), (d) => {
      if (page === 'final') {
        exam = d[1].examLabel || 'Exam';
        cols = ['ASAT'];
        rows = d[0].students.map((s) => ({ no: s.no, name: s.name, values: { ASAT: s.scores.ASAT }, calc: s.calc }));
      } else {
        cols = COLUMNS;
        rows = d.students.map((s) => ({ no: s.no, name: s.name, values: { ...s.scores } }));
      }
      draw();
    });
  };

  const total = (r) => {
    if (page !== 'final') return chapterScore(r.values);
    const have = [1, 2, 3].map((n) => r.calc['Chapter ' + n]).filter((v) => v !== '');
    if (!have.length && r.values.ASAT === '') return '';
    const all = have.concat(Number(r.values.ASAT) || 0);
    return Math.round(Math.round((all.reduce((a, b) => a + b, 0) / all.length) * 100) / 100);
  };
  // Before the last test every score is low, so it only turns red once that test is in.
  const totalCell = (r) => { const t = total(r); return `<b class="${t !== '' && t < 75 && Number(r.values[page === 'final' ? 'ASAT' : 'Summative']) ? 'low' : ''}">${t === '' ? '' : t}</b>`; };

  function draw() {
    if (!rows.length) { box.innerHTML = `<div class="card">${empty('No students in this class', 'Pick another class.')}</div>`; return; }
    const given = page === 'final' ? ['Chapter 1', 'Chapter 2', 'Chapter 3'] : [];
    box.innerHTML = `<div class="card sheetwrap"><table class="grid"><thead><tr><th scope="col" class="n">No</th><th scope="col" class="who">Name</th>${given.map((c) => `<th scope="col">${c}</th>`).join('')}${cols.map((c) => `<th scope="col">${c === 'ASAT' ? esc(exam) : c}</th>`).join('')}<th scope="col">${page === 'final' ? 'Final score' : 'Chapter score'}</th></tr></thead>
      <tbody>${rows.map((r, i) => `<tr><td class="n">${r.no}</td><th scope="row" class="who">${esc(r.name)}</th>${given.map((c) => `<td class="calc">${r.calc[c]}</td>`).join('')}${cols.map((c, j) => `<td><input inputmode="decimal" autocomplete="off" maxlength="6" data-r="${i}" data-c="${j}" value="${esc(r.values[c])}" aria-label="${esc(r.name)}, ${c === 'ASAT' ? esc(exam) : c}"></td>`).join('')}<td class="calc" data-total="${i}">${totalCell(r)}</td></tr>`).join('')}</tbody></table></div>
      <p class="note">${page === 'final' ? `An empty ${esc(exam)} counts as 0.` : 'Tasks count 20%, Formative 30%, Summative 50%. An empty box counts as 0.'} Red means below 75 after the ${page === 'final' ? esc(exam) : 'Summative'}.</p>`;
  }
  const input = (r, c) => box.querySelector(`input[data-r="${r}"][data-c="${c}"]`);

  function put(r, c, value) {
    const key = cols[c];
    if (String(rows[r].values[key]) === String(value)) return;
    rows[r].values[key] = value;
    waiting.set(r + ',' + c, value);
    box.querySelector(`[data-total="${r}"]`).innerHTML = totalCell(rows[r]);
    tell('Saving');
    clearTimeout(timer);
    timer = setTimeout(flush, 500);
  }

  async function flush() {
    clearTimeout(timer);
    if (saving || !waiting.size) return;
    saving = true;
    const part = [...waiting].slice(0, 300), chapter = page === 'final' ? '' : String(Number(page) + 3);
    const changes = part.map(([k, value]) => { const [r, c] = k.split(','); return { studentNo: rows[r].no, column: cols[c], chapter, value }; });
    try {
      await call('saveScores', { className: currentClass(), changes });
      // A box changed again while this was on its way stays in the list.
      part.forEach(([k, v]) => { if (waiting.get(k) === v) waiting.delete(k); });
      tell(waiting.size ? 'Saving' : 'All scores saved.');
    } catch (e) {
      saving = false;
      tell(say(e) + ' Your scores are not saved yet. Trying again soon.', true);
      timer = setTimeout(flush, 5000);
      return;
    }
    saving = false;
    if (waiting.size) return flush();
  }
  // Finishes the last save before leaving. False only when the server could not be reached.
  const done = async () => { while (saving) await new Promise((r) => setTimeout(r, 60)); await flush(); return !waiting.size; };

  box.addEventListener('change', (e) => {
    const i = e.target;
    if (i.dataset.r === undefined) return;
    const v = readScore(i.value);
    i.classList.toggle('wrong', v === null);
    if (v === null) { tell('A score is a number from 0 to 100.', true); return; }
    i.value = v;
    put(+i.dataset.r, +i.dataset.c, v);
  });
  box.addEventListener('focusin', (e) => { if (e.target.dataset.r !== undefined) e.target.select(); });
  box.addEventListener('keydown', (e) => {
    const i = e.target;
    if (i.dataset.r === undefined) return;
    const step = { Enter: [e.shiftKey ? -1 : 1, 0], ArrowDown: [1, 0], ArrowUp: [-1, 0] }[e.key];
    if (!step) return;
    e.preventDefault();
    const next = input(+i.dataset.r + step[0], +i.dataset.c + step[1]);
    if (next) next.focus(); else i.blur();
  });
  box.addEventListener('paste', (e) => {
    const i = e.target;
    if (i.dataset.r === undefined) return;
    const cells = readPaste(e.clipboardData.getData('text'));
    if (cells.length === 1 && cells[0].length === 1) return;
    e.preventDefault();
    const got = placePaste(cells, +i.dataset.r, +i.dataset.c, rows.length, cols.length);
    got.cells.forEach(({ row, col, value }) => { const el = input(row, col); el.value = value; el.classList.remove('wrong'); put(row, col, value); });
    toast(`${got.cells.length} scores pasted.` + (got.bad ? ` ${got.bad} were not numbers from 0 to 100, so they were skipped.` : '') + (got.outside ? ` ${got.outside} did not fit.` : ''));
  });

  // All classes in one file, one sheet each: every score and the days present, sick, permit and absent.
  async function excel(b) {
    if (!(await done())) { tell('Wait for the internet, your scores are not saved yet.', true); return; }
    try {
      const sheets = await busy(b, 'Making the file', async () => {
        const out = [];
        for (const className of CLASSES) {
          const [final, classData, semester, ...chapters] = await bundle([{ action: 'getFinalScores', className }, { action: 'getClassData', className }, { action: 'getSemester' },
            ...[4, 5, 6].map((chapter) => ({ action: 'getChapterScores', className, chapter }))]);
          out.push({ name: classLabel(className), rows: reportRows({ final, chapters, classData, exam: semester.examLabel || 'Exam' }) });
        }
        return out;
      });
      const url = URL.createObjectURL(new Blob([workbook(sheets)], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }));
      const a = Object.assign(document.createElement('a'), { href: url, download: `EngQuest scores ${todayJakarta()}.xlsx` });
      document.body.append(a); a.click(); a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 60000);
      toast('The Excel file is in your Downloads.');
    } catch (e) { tell(say(e), true); }
  }

  // Changing page or class waits for the last save, so a score never lands in the wrong place.
  async function move(fn) { if (!(await done())) { tell('Wait for the internet, your scores are not saved yet.', true); return false; } fn(); load(); return true; }
  root.addEventListener('click', (e) => { const b = e.target.closest('[data-act=page]'); if (b) move(() => { page = b.dataset.id; }); });
  $('[data-excel]', root).addEventListener('click', (e) => excel(e.currentTarget));
  onClass(root, load, async () => { const ok = await done(); if (!ok) toast('Your last scores are not saved yet. Check your internet first.'); return ok; });
  load();
}
