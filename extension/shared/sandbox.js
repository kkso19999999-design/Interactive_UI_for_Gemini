/* Sandboxed host frame: isolates untrusted HTML/SVG canvases from host CSP & Trusted Types */
(function () {
  'use strict';

  var stage = document.getElementById('stage');
  var currentId = '';

  function applyHtml(html) {
    if (!stage) return;
    stage.setAttribute('sandbox', 'allow-scripts');
    stage.srcdoc = String(html || '');
  }

  window.addEventListener('message', function (ev) {
    var d = ev && ev.data;
    if (!d || typeof d !== 'object') return;

    if (d.type === 'iufg_render') {
      currentId = String(d.id || '');
      applyHtml(d.html);
      return;
    }

    if (d.type === 'prism_resize') {
      if (window.parent && window.parent !== window) {
        window.parent.postMessage({
          type: 'prism_resize',
          id: d.id || currentId,
          height: d.height
        }, '*');
      }
    }
  });

  if (window.parent && window.parent !== window) {
    window.parent.postMessage({ type: 'iufg_sandbox_ready' }, '*');
  }
})();
