// Choosing, shrinking and sending photos for one task.
import { call } from './api.js';
import { $, NO_NET, icon } from './ui.js';

const MAX = 10;
const LONG_SIDE = 1280;
const QUALITY = 0.6;

async function shrink(file) {
  const url = URL.createObjectURL(file);
  try {
    const img = new Image();
    img.src = url;
    await img.decode();
    const k = Math.min(1, LONG_SIDE / Math.max(img.naturalWidth, img.naturalHeight));
    const c = document.createElement('canvas');
    c.width = Math.round(img.naturalWidth * k);
    c.height = Math.round(img.naturalHeight * k);
    c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
    return c.toDataURL('image/jpeg', QUALITY);
  } finally { URL.revokeObjectURL(url); }
}

// Draws the sender inside `box`. Calls `done()` after the server has the photos.
export function mountSender(box, task, dialog, done) {
  const again = task.photos.length > 0;
  let photos = [], sending = false, ticket = '';
  box.innerHTML = `<h3>${again ? 'Send new photos' : 'Send your work'}</h3>
    ${again ? '<p class="note">New photos replace the ones you sent before.</p>' : ''}
    <div class="thumbs" data-new></div>
    <div class="pick"><label class="btn quiet">${icon('camera')}Take a photo<input type="file" accept="image/*" capture="environment"></label>
    <label class="btn quiet">${icon('photos')}Choose photos<input type="file" accept="image/*" multiple></label></div>
    <p class="error" role="alert"></p><button type="button" class="btn wide" data-send disabled>Send</button>`;
  const grid = $('[data-new]', box), sendBtn = $('[data-send]', box), error = $('.error', box);
  const inputs = [...box.querySelectorAll('input')];

  function draw() {
    grid.innerHTML = photos.map((p, i) => `<figure><span class="thumb"><img src="${p}" alt="Photo ${i + 1}"></span><button type="button" class="link danger" data-drop="${i}" ${sending ? 'disabled' : ''}>Remove</button></figure>`).join('');
    sendBtn.disabled = sending || !photos.length;
    sendBtn.textContent = sending ? 'Sending. Please wait' : photos.length ? `Send ${photos.length} ${photos.length === 1 ? 'photo' : 'photos'}` : 'Send';
    inputs.forEach((i) => { i.disabled = sending || photos.length >= MAX; i.parentElement.classList.toggle('off', i.disabled); });
  }

  box.addEventListener('change', async (e) => {
    const files = [...(e.target.files || [])];
    e.target.value = '';
    if (!files.length) return;
    error.textContent = '';
    const room = MAX - photos.length;
    const made = await Promise.all(files.slice(0, room).map((f) => shrink(f).catch(() => null)));
    photos.push(...made.filter(Boolean));
    ticket = '';
    const bad = made.filter((x) => !x).length;
    if (files.length > room) error.textContent = `You can send ${MAX} photos at most. The rest were left out.`;
    else if (bad) error.textContent = bad === 1 ? '1 file is not a photo.' : bad + ' files are not photos.';
    draw();
  });
  grid.addEventListener('click', (e) => {
    const b = e.target.closest('[data-drop]');
    if (!b) return;
    photos.splice(+b.dataset.drop, 1);
    ticket = '';
    draw();
  });

  // While sending, the sheet stays open so the upload is not cut off by a stray tap.
  const hold = (e) => {
    if (!box.isConnected) { dialog.removeEventListener('cancel', hold); return; }
    if (sending || (photos.length && !confirm('Close without sending your photos?'))) e.preventDefault();
  };
  dialog.addEventListener('cancel', hold);

  sendBtn.addEventListener('click', async () => {
    sending = true;
    error.textContent = '';
    draw();
    // The same ticket on a second try tells the server it is the same upload, so nothing is saved twice.
    ticket = ticket || 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);
    let res = null;
    try { res = await call('submitTaskPhoto', { taskKey: task.key, images: photos, rid: ticket }, { timeout: 90000 }); }
    catch { /* shown below */ }
    sending = false;
    if (res && res.success) { photos = []; done(res); return; }
    draw();
    error.textContent = res ? res.error || 'It did not work. Please try again.' : NO_NET + ' Your photos are still here.';
  });
  draw();
}
