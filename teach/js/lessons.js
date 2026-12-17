// Lessons: the files students see, by chapter, for one grade.
import { driveId, placeFiles, safeLink, youtubeId } from '../../student/js/logic.js';
import { $, busy, closeSheet, empty, esc, openSheet, segments, toast } from '../../student/js/ui.js';
import { bundle, call, currentGrade, fill, head, say, sure } from './common.js';
import { PLACES } from './logic.js';

let grade = '';

export function lessons(root) {
  grade = grade || currentGrade();
  let files = {}, names = [];
  root.innerHTML = head('Lessons', 'Files your students can open.', '<button type="button" class="btn" data-add>Add a file</button>') + '<div id="tabs"></div><div id="box"></div>';
  const box = $('#box', root);
  const load = () => {
    $('#tabs', root).innerHTML = segments('grade', [['10', 'Grade 10'], ['11', 'Grade 11']], grade);
    return fill(box, () => bundle([...PLACES.map(([chapter]) => ({ action: 'getMaterials', grade, chapter })), { action: 'getUnitNames', grade }]), (r) => {
      files = Object.fromEntries(PLACES.map(([id], i) => [id, r[i].materials || []]));
      names = r[PLACES.length].names || [];
      draw();
    });
  };
  const line = (place, f, i, label) => `<div class="row"><span class="row-text"><b>${esc(label || f.title)}</b>${label ? `<small>${esc(f.title)}</small>` : ''}</span><a class="link" href="${esc(openLink(f))}" target="_blank" rel="noopener">Open</a><button type="button" class="link danger" data-del="${place}:${i}">Delete</button></div>`;
  const openLink = (f) => (f.fileType === 'yt' ? 'https://www.youtube.com/watch?v=' + encodeURIComponent(f.fileId) : safeLink(f.link));

  function taskLines(place) {
    const list = files[place], { slots, extra } = placeFiles(list);
    const at = (f) => list.findIndex((x) => x.link === f.link && x.addedAt === f.addedAt && x.title.endsWith(f.title === 'Instructions' ? '' : f.title));
    return slots.map((f, i) => (f ? line(place, f, at(f), 'Task ' + (i + 1)) : '')).join('') + extra.map((f) => line(place, f, at(f))).join('');
  }
  function draw() {
    const part = (id, title, nothing) => `<section class="group"><h2>${title}</h2><div class="card">${files[id].length ? (id.startsWith('assign') ? taskLines(id) : files[id].map((f, i) => line(id, f, i)).join('')) : empty('Nothing here yet', nothing)}<button type="button" class="link" data-add="${id}">Add a file</button></div></section>`;
    box.innerHTML = [1, 2, 3].map((n) => `<div class="chapter"><form class="inline name" data-ch="${n}"><label>Chapter ${n} name<input maxlength="60" value="${esc(names[n - 1] || '')}"></label><button class="btn quiet" hidden>Save name</button></form>
      <div class="columns">${part('assign' + n, 'Tasks', 'Add the instructions for each task.')}${part(String(n), 'Lessons', 'Add slides or a PDF.')}</div></div>`).join('') +
      `<div class="columns">${part('reading', 'Reading', 'Add a story or text.')}${part('video', 'Videos', 'Add a YouTube link.')}</div>`;
  }

  function add(place) {
    const body = openSheet('Add a file', `<form class="add"><label>Where<select id="fPlace">${PLACES.map(([id, l]) => `<option value="${id}"${id === place ? ' selected' : ''}>${l}</option>`).join('')}</select></label>
      <label id="fTaskBox">Which task<select id="fTask"><option>1</option><option>2</option><option>3</option></select></label>
      <label>Title<input id="fTitle" maxlength="100" required placeholder="What students will read"></label>
      <label>Link<input id="fLink" type="url" required placeholder="Paste a Google Drive or YouTube link"></label>
      <p class="note">In Google Drive, set the file to "Anyone with the link", or students cannot open it.</p><p class="error" role="alert"></p><button class="btn wide">Add for Grade ${grade}</button></form>`);
    const where = $('#fPlace', body), sync = () => {
      const t = where.value.startsWith('assign');
      $('#fTaskBox', body).hidden = !t;
      if (t) { const free = placeFiles(files[where.value]).slots.indexOf(null); $('#fTask', body).value = free < 0 ? '1' : String(free + 1); }
    };
    where.addEventListener('change', sync);
    sync();
    $('form', body).addEventListener('submit', async (e) => {
      e.preventDefault();
      const error = $('.error', body), link = safeLink($('#fLink').value.trim()), chapter = where.value, yt = youtubeId(link), id = yt || driveId(link);
      let title = $('#fTitle').value.trim();
      if (!link) { error.textContent = 'Paste a full link that starts with https.'; return; }
      if (chapter === 'video' && !yt) { error.textContent = 'This is not a YouTube link.'; return; }
      if (/drive\.google\.com\/drive\/folders/.test(link)) { error.textContent = 'This is a folder. Open the file in Drive and copy its own link.'; return; }
      if (chapter.startsWith('assign')) {
        const n = $('#fTask').value;
        if (placeFiles(files[chapter]).slots[n - 1]) { error.textContent = `Task ${n} already has a file. Delete it first.`; return; }
        title = `Task ${n} ${title.replace(/^\s*task\s*\d+[\s:.,-]*/i, '')}`;
      }
      try { await busy($('.btn', body), 'Adding', () => call('addMaterial', { grade, chapter, title, fileType: yt ? 'yt' : 'file', ...(id ? { fileId: id } : { link }) })); }
      catch (err) { error.textContent = say(err); return; }
      closeSheet();
      toast('Added. Students can see it now.');
      load();
    });
  }

  root.addEventListener('click', async (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    if (b.dataset.act === 'grade') { grade = b.dataset.id; load(); }
    else if ('add' in b.dataset) add(b.dataset.add || 'assign1');
    else if (b.dataset.del && sure(b, 'Tap again')) {
      const [chapter, i] = b.dataset.del.split(':'), f = files[chapter][i];
      try { await busy(b, 'Deleting', () => call('deleteMaterial', { grade, chapter, fileId: f.fileId || f.link })); toast('File deleted.'); load(); } catch (err) { toast(say(err)); }
    }
  });
  box.addEventListener('input', (e) => { const f = e.target.closest('form.name'); if (f) $('button', f).hidden = e.target.value.trim() === (names[f.dataset.ch - 1] || ''); });
  box.addEventListener('submit', async (e) => {
    const f = e.target.closest('form.name');
    if (!f) return;
    e.preventDefault();
    const next = [0, 1, 2].map((i) => names[i] || '');
    next[f.dataset.ch - 1] = $('input', f).value.trim();
    try { await busy($('button', f), 'Saving', () => call('setUnitNames', { grade, names: JSON.stringify(next) })); } catch (err) { toast(say(err)); return; }
    names = next;
    $('button', f).hidden = true;
    toast('Chapter name saved.');
  });
  load();
}
