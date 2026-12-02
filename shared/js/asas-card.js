/* My ASAS card on the grade 10 and 11 Home: shown once the teacher opens My ASAS (server setting asas_open)
   and links to asas.html. Sits under the Chronicle banner when there is one.
   ?asasdemo=1 shows the card without asking the server (preview only). */
(function (global) {
  var KEY = 'eq_asas_open';
  var TTL = 10 * 60 * 1000;
  var base = document.currentScript && document.currentScript.src || location.href;
  var pageUrl = new URL('../../asas.html', base).href;
  // Grade 11 Home is teal, grade 10 is blue.
  var C = /\/grade11\//.test(location.pathname) ? '#0f766e' : '#2450E0';

  function card() {
    var main = document.querySelector('main') || document.body;
    if (!main || document.getElementById('eq-asas-card')) return;
    var a = document.createElement('a');
    a.id = 'eq-asas-card';
    a.href = pageUrl;
    a.innerHTML = '<span class="eqa-i" aria-hidden="true">📝</span><span class="eqa-t"><b>Hasil ASAS-mu sudah keluar</b>' +
      '<small>Lihat nilai PG dan alasan setiap poin Uraian.</small></span><span class="eqa-go" aria-hidden="true">→</span>';
    var st = document.createElement('style');
    st.textContent =
      '#eq-asas-card{display:flex;align-items:center;gap:12px;margin:0 0 16px;padding:14px 16px;border-radius:18px;background:#fff;border:1.5px solid ' + C + ';color:#1A1D29;text-decoration:none;font-family:"Nunito",system-ui,sans-serif}' +
      '#eq-asas-card .eqa-i{font-size:26px}#eq-asas-card .eqa-t{flex:1;display:flex;flex-direction:column}' +
      '#eq-asas-card b{font-weight:900;font-size:16px}#eq-asas-card small{font-weight:700;font-size:13px;color:#5B6275}' +
      '#eq-asas-card .eqa-go{font-weight:900;color:' + C + ';font-size:20px}' +
      '#eq-asas-card:focus-visible{outline:3px solid ' + C + ';outline-offset:3px}';
    document.head.appendChild(st);
    var banner = document.getElementById('eq-chronicle-banner');
    if (banner && banner.parentNode === main) main.insertBefore(a, banner.nextSibling);
    else main.insertBefore(a, main.firstChild);
  }

  function check() {
    if (/[?&]asasdemo=1/.test(location.search)) { card(); return; }
    var profile = global.EQStudent ? global.EQStudent.read() : null;
    if (!profile || !profile.hasProfile || !global.EQApi) return;
    var cls = profile.classId;
    try {
      var c = JSON.parse(global.sessionStorage.getItem(KEY) || 'null');
      if (c && c.cls === cls && Date.now() - c.at < TTL) { if (c.open) card(); return; }
    } catch (e) {}
    global.EQApi.get({ action: 'getMyAsas', className: cls, studentNo: profile.studentNo })
      .then(function (r) {
        var open = !!(r && r.open);
        try { global.sessionStorage.setItem(KEY, JSON.stringify({ cls: cls, open: open, at: Date.now() })); } catch (e) {}
        if (open) card();
      })
      .catch(function () {});
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', check);
  else check();
})(window);
