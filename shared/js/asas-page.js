/* My ASAS: one student's ASAS English result (grade 10 or 11) — Total, Uraian part by part (each point of
   the answer key's guide with ✓/✗ and the reason on the ✗ line), then the PG answers (40 or 45).
   Data comes from the server (getMyAsas); ?demo=1 shows samples/asas-demo.json instead (?demo=<name> shows samples/asas-<name>.json). */
(function () {
  var $ma = document.getElementById('ma');
  var demo = new URLSearchParams(location.search).get('demo');

  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }
  function inApp() { return !!(window.EngQuestApp && window.EngQuestApp.profile); }
  function homeUrl(p) { return (String(p && p.grade) === '11' ? 'grade11' : 'grade10') + '/index.html'; }

  // The app hands its profile over; the website reads the one the student pages saved.
  function profile() {
    if (inApp()) { try { return JSON.parse(window.EngQuestApp.profile()); } catch (e) {} }
    var p = window.EQStudent ? window.EQStudent.read() : null;
    return p && p.hasProfile ? { grade: p.grade, classId: p.classId, studentNo: p.studentNo, name: p.studentName } : null;
  }

  function who(p) {
    var cls = window.EQStudent ? window.EQStudent.classLabel(p.classId) : p.classId;
    var canSwitch = inApp() ? !!window.EngQuestApp.logOut : !!window.EQStudent;
    return '<div class="ma-who"><b>' + esc(p.name || 'Student') + '</b><span>' + esc(cls) + ' · No. ' + esc(p.studentNo) + '</span>' +
      (canSwitch ? '<button type="button" class="ma-notme">Bukan kamu? Ganti nama</button>' : '') + '</div>';
  }
  function wireWho(p) {
    var btn = $ma.querySelector('.ma-notme');
    if (!btn) return;
    btn.onclick = function () {
      if (inApp()) { window.EngQuestApp.logOut(); return; }
      window.EQStudent.clear();
      location.href = homeUrl(p);
    };
  }
  function homeLink(p) { return inApp() ? '' : '<a class="ma-home" href="' + homeUrl(p) + '">← Kembali ke Home</a>'; }

  function message(p, title, text, retry) {
    $ma.innerHTML = (p ? who(p) : '') + '<div class="ma-msg"><h1>' + esc(title) + '</h1><p>' + esc(text) + '</p>' +
      (retry ? '<button type="button" class="ma-btn" id="ma-retry">Coba lagi</button>' : '') + '</div>' + (p ? homeLink(p) : '');
    if (retry) document.getElementById('ma-retry').onclick = retry;
    if (p) wireWho(p);
  }

  function partHtml(pt) {
    var full = pt.score === pt.max;
    var h = '<div class="ma-part' + (full ? ' is-full' : '') + '"><div class="ma-ph"><b>' + esc(pt.part) + '</b>' +
      '<span class="ma-sc">' + pt.score + '/' + pt.max + '</span></div>';
    if (pt.blank) {
      h += '<p class="ma-it no">✗ Tidak dijawab</p>';
    } else if (full && !pt.note) {
      h += '<p class="ma-it ok">✓ Benar!</p>';
    } else {
      pt.items.forEach(function (it) {
        var ok = it.pts === it.max;
        h += '<p class="ma-it ' + (ok ? 'ok' : 'no') + '"><span class="ma-mk">' + (ok ? '✓' : '✗') + '</span>' +
          '<span class="ma-lb">' + esc(it.label) + ' <b>' + it.pts + '/' + it.max + '</b>' +
          (ok ? '' : '<span class="ma-why">' + esc(it.why) + '</span>') + '</span></p>';
      });
      if (pt.note) h += '<p class="ma-note">' + esc(pt.note) + '</p>';
    }
    if (pt.appreciation) h += '<p class="ma-apr">+1 apresiasi karena sudah mencoba menjawab</p>';
    if (!full && pt.model) h += '<p class="ma-model"><span>Contoh</span>' + esc(pt.model) + '</p>';
    return h + '</div>';
  }

  // Grade 11 gets the teal colours (body.g11 in asas.css).
  function tint(p) {
    var g11 = !!p && (String(p.grade) === '11' || /^XIF/.test(String(p.classId || p.cls || '')));
    document.body.classList.toggle('g11', g11);
    var m = document.querySelector('meta[name="theme-color"]');
    if (m) m.content = g11 ? '#0F766E' : '#2450E0';
  }

  function render(p, r, notes) {
    tint(p);
    var qs = r.uraian.parts.map(function (x) { return x.part.slice(0, 2); }).filter(function (q, i, a) { return a.indexOf(q) === i; });
    var urMax = r.uraian.parts.reduce(function (s, x) { return s + x.max; }, 0), pgN = r.pg.key.length;
    var h = who(p) + '<header class="ma-top"><p class="ma-k">ASAS Bahasa Inggris · Semester 1</p><h1>My ASAS</h1>' +
      '<div class="ma-scores"><div class="ma-total"><b>' + r.total + '</b><span>Total /100</span></div>' +
      '<div><b>' + r.pg.score + '</b><span>PG /' + pgN + '</span></div><div><b>' + r.uraian.score + '</b><span>Uraian /' + urMax + '</span></div></div></header>';

    h += '<section class="ma-sec"><h2>Uraian</h2><p class="ma-hint">Setiap bagian dinilai per poin. ✗ menunjukkan poin yang hilang dan alasannya.</p>';
    qs.forEach(function (q) {
      var parts = r.uraian.parts.filter(function (x) { return x.part.indexOf(q) === 0; });
      var got = parts.reduce(function (s, x) { return s + x.score; }, 0);
      var max = parts.reduce(function (s, x) { return s + x.max; }, 0);
      h += '<div class="ma-q"><h3>Nomor ' + q + '<span>' + got + '/' + max + '</span></h3>' + parts.map(partHtml).join('') + '</div>';
    });
    h += '</section>';

    var a = r.pg.answers, k = r.pg.key, wrong = 0;
    h += '<section class="ma-sec"><h2>Pilihan Ganda</h2><p class="ma-hint">Merah = salah: jawabanmu → jawaban yang benar.</p><div class="ma-grid">';
    for (var i = 0; i < pgN; i++) {
      var ok = a.charAt(i) === k.charAt(i);
      if (!ok) wrong++;
      var mine = a.charAt(i) === '-' ? '–' : a.charAt(i);
      var note = notes && notes[i] ? ' data-note="' + esc(notes[i]) + '"' : '';
      h += '<div class="ma-pg ' + (ok ? 'ok' : 'no') + '"' + note + '><span>' + (i + 1) + '</span><b>' + (ok ? '✓' : esc(mine) + '→' + esc(k.charAt(i))) + '</b></div>';
    }
    h += '</div><p class="ma-hint">' + (pgN - wrong) + ' benar, ' + wrong + ' salah.</p>';
    if (notes) h += '<div id="ma-pgnote" class="ma-pgnote" hidden></div>';
    h += '</section>' + homeLink(p);
    $ma.innerHTML = h;
    wireWho(p);
    if (notes) {
      var box = document.getElementById('ma-pgnote');
      $ma.querySelectorAll('.ma-pg[data-note]').forEach(function (el) {
        el.tabIndex = 0;
        el.onclick = function () { box.hidden = false; box.textContent = 'No. ' + el.querySelector('span').textContent + ': ' + el.getAttribute('data-note'); };
      });
    }
  }

  function load() {
    var p = demo ? { grade: '10', classId: 'XE1', studentNo: 99, name: 'Demo Student' } : profile();
    if (!p) { message(null, 'My ASAS', 'Pilih namamu dulu di halaman Home, lalu buka lagi halaman ini.'); return; }
    var req = demo
      ? fetch('samples/asas-' + (demo === '1' ? 'demo' : demo.replace(/[^a-z0-9-]/g, '')) + '.json').then(function (r) { return r.json(); })
      : window.EQApi.get({ action: 'getMyAsas', className: p.classId, studentNo: p.studentNo });
    tint(p);
    $ma.innerHTML = '<p class="ma-loading">Memuat hasil ASAS-mu…</p>';
    req.then(function (res) {
      if (!res || res.error) { message(p, 'My ASAS', (res && res.error) || 'Belum bisa memuat.', load); return; }
      if (!res.open) { message(p, 'My ASAS', 'My ASAS belum dibuka.'); return; }
      if (!res.result) { message(p, 'My ASAS', 'Belum ada hasil ASAS untukmu.'); return; }
      if (demo) { p.name = res.result.name; p.classId = res.result.cls; p.studentNo = res.result.examNo; }
      render(p, res.result, res.pgNotes);
    }).catch(function () { message(p, 'My ASAS', 'Tidak bisa terhubung. Cek internetmu.', load); });
  }
  load();
})();
