/* English Quest shared API helpers */
(function(global) {
  var API_URL = 'https://engquest-api.engquestviska.workers.dev/exec';
  var classConfig = global.EQClasses || null;
  var CLASS_LABELS = classConfig ? classConfig.labels : {
    XE1: 'X E-1',
    XE2: 'X E-2',
    XE3: 'X E-3',
    XE4: 'X E-4',
    XE5: 'X E-5',
    XIF7: 'XI F-7',
    XIF8: 'XI F-8',
    XIF9: 'XI F-9'
  };
  var CLASSES = classConfig ? classConfig.all.map(function(item) { return item.id; }) : Object.keys(CLASS_LABELS);
  var GRADE10_CLASSES = classConfig ? classConfig.idsForGrade('10') : ['XE1', 'XE2', 'XE3', 'XE4', 'XE5'];
  var GRADE11_CLASSES = classConfig ? classConfig.idsForGrade('11') : ['XIF7', 'XIF8', 'XIF9'];

  // Apps Script web apps do NOT send CORS headers, so a normal cross-origin
  // fetch() can never read the response — it just hangs/redirects for many
  // seconds before failing, delaying every call. So we go straight to JSONP
  // (a <script> tag), which is the only path that actually works here.
  function attemptGet(params) {
    return new Promise(function(resolve, reject) {
      var cb = 'cb_' + Date.now() + '_' + Math.random().toString(36).slice(2);
      var p = Object.assign({}, params, { callback: cb, _t: Date.now() });
      var script = document.createElement('script');
      var timer = setTimeout(function() { cleanup(); reject(new Error('Connection timed out')); }, 20000);
      function cleanup() {
        delete global[cb];
        clearTimeout(timer);
        if (script.parentNode) script.parentNode.removeChild(script);
      }
      global[cb] = function(data) { cleanup(); resolve(data); };
      script.onerror = function() { cleanup(); reject(new Error('Network error')); };
      script.src = API_URL + '?' + new URLSearchParams(p);
      document.body.appendChild(script);
    });
  }

  // Requests that carry the teacher login go in the request body, never in the link, so the
  // password does not end up in browser history or server logs. Values are sent as text, the
  // same as they would be in a link, so the server reads them exactly as before.
  function attemptPost(params) {
    var body = {};
    Object.keys(params).forEach(function(k) { body[k] = String(params[k]); });
    var ctrl = typeof AbortController === 'function' ? new AbortController() : null;
    var timer = setTimeout(function() { if (ctrl) ctrl.abort(); }, 20000);
    return fetch(API_URL, {
      method: 'POST',
      // text/plain keeps this a "simple" request (no extra preflight round trip).
      headers: { 'Content-Type': 'text/plain;charset=utf-8' },
      body: JSON.stringify(body),
      signal: ctrl ? ctrl.signal : undefined
    }).then(function(res) {
      if (!res.ok && res.status !== 500) throw new Error('Network error (' + res.status + ')');
      return res.json();
    }).catch(function(err) {
      throw new Error(err && err.name === 'AbortError' ? 'Connection timed out' : 'Network error');
    }).finally(function() { clearTimeout(timer); });
  }

  // A teacher save gets a one-time request id. If the connection drops and the request is
  // sent again, the server sees the same id and does not apply the save a second time.
  function needsRequestId(params) {
    var action = String(params.action || '');
    return !!params.password && !params.rid && action !== 'checkLogin' && !/^get/i.test(action);
  }

  function keyOf(params) {
    return JSON.stringify(Object.keys(params).sort().map(function(k) { return [k, String(params[k])]; }));
  }

  // Reads fetched ahead of time in one bundle (see prefetch). A read that matches one waits for
  // the bundle instead of making its own request; if the bundle fails it asks on its own.
  var PREFETCH_MS = 15000;
  var prefetched = {};
  function fromBundle(key, params) {
    var b = prefetched[key];
    if (!b || (b.at && Date.now() - b.at > PREFETCH_MS)) return null;
    return b.promise.then(function(answer) { return answer === undefined ? apiGet(params) : answer; });
  }

  // Sends several public reads as ONE request ('batch'). Call it as early as possible; the
  // individual EQApi.get calls made afterwards are answered from it. Calls must use the same
  // parameters the page will ask with.
  function prefetch(calls) {
    var bundle = new Promise(function(resolve) {
      function send() {
        apiGet({ action: 'batch', calls: JSON.stringify(calls) })
          .then(function(res) { resolve(res && res.success && Array.isArray(res.results) ? res.results : null); },
                function() { resolve(null); });
      }
      // The request is a <script> in <body>, so wait for the body to exist.
      if (document.body) send(); else document.addEventListener('DOMContentLoaded', send);
    });
    calls.forEach(function(call, i) {
      var entry = { at: 0, promise: null };
      // undefined = "not in the bundle, ask on your own" (bundle failed, or this part errored).
      entry.promise = bundle.then(function(results) {
        entry.at = Date.now();
        var r = results && results[i];
        return r && !r.error ? r : undefined;
      });
      prefetched[keyOf(call)] = entry;
    });
  }

  // Identical reads asked for at the same moment (e.g. two parts of a page both wanting the
  // class's XP) share one request instead of each making their own.
  var inFlight = {};
  function sharedGet(params) {
    if (params.password || params.pin || !/^get/i.test(String(params.action || ''))) return apiGet(params);
    var key = keyOf(params);
    if (!inFlight[key]) {
      inFlight[key] = fromBundle(key, params) || apiGet(params);
      var forget = function() { delete inFlight[key]; };
      inFlight[key].then(forget, forget);
    }
    // Each caller gets its own copy, so one part of the page changing it can't affect another.
    return inFlight[key].then(function(data) { return data == null ? data : JSON.parse(JSON.stringify(data)); });
  }

  // Retry transient transport failures (e.g. a 429 "too many requests" rate-limit)
  // with exponential backoff. A real response — including an {error:...} payload —
  // resolves and is NOT retried; only network/rate-limit failures back off.
  function apiGet(params, _attempt) {
    _attempt = _attempt || 0;
    if (!_attempt && needsRequestId(params)) {
      params = Object.assign({}, params, { rid: 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10) });
    }
    var attempt = (params.password || params.pin) ? attemptPost : attemptGet; // secrets go in the body, never the link
    return attempt(params).catch(function(err) {
      if (_attempt < 3) {
        var delay = 800 * Math.pow(2, _attempt); // 0.8s → 1.6s → 3.2s
        return new Promise(function(resolve) { setTimeout(resolve, delay); })
          .then(function() { return apiGet(params, _attempt + 1); });
      }
      throw err;
    });
  }

  // POST a JSON body (used for large payloads like image uploads that can't fit
  // in a GET URL). Apps Script web apps don't return CORS headers, so we send a
  // "simple" text/plain request in no-cors mode: the request executes on the
  // server but the response is opaque (unreadable). Callers confirm success with
  // a follow-up GET (e.g. getMySubmissions) rather than reading the response.
  function apiPost(body) {
    return fetch(API_URL, {
      method: 'POST',
      mode: 'no-cors',
      headers: { 'Content-Type': 'text/plain;charset=utf-8' },
      body: JSON.stringify(body)
    });
  }

  global.EQApi = {
    url: API_URL,
    classes: CLASSES,
    grade10Classes: GRADE10_CLASSES,
    grade11Classes: GRADE11_CLASSES,
    classLabels: CLASS_LABELS,
    get: sharedGet,
    prefetch: prefetch,
    post: apiPost
  };
})(window);
