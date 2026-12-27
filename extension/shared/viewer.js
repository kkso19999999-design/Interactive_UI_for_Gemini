/* Dedicated sandboxed Canvas Viewer tab */
(function () {
  'use strict';

  const IUFG = window.IUFG;
  let item = null;
  let code = '';
  let backdrop = 'obsidian';
  let viewport = 'desktop';

  function showToast(msg) {
    const el = document.getElementById('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    setTimeout(() => el.classList.add('hidden'), 2200);
  }

  let sandbox = null;

  function render() {
    if (!item) return;
    const stage = document.getElementById('stage');
    if (!sandbox) {
      sandbox = IUFG.createSandboxFrame({ loading: 'eager' });
      stage.appendChild(sandbox.iframe);
    }
    stage.classList.toggle('mobile', viewport === 'mobile');
    sandbox.render(item.type, code, { backdrop, viewport });
  }

  async function init() {
    const params = new URLSearchParams(location.search);
    const key = params.get('key') || '';
    const loaded = await IUFG.loadAllState();
    backdrop = loaded.prefs.defaultBackdrop || 'obsidian';
    viewport = loaded.prefs.defaultViewport || 'desktop';

    item = loaded.canvases.find((c) => c.key === key) || null;
    if (!item) {
      for (const snap of loaded.snapshots) {
        const hit = (snap.canvases || []).find((c) => c.key === key);
        if (hit) { item = hit; break; }
      }
    }
    if (!item) {
      document.getElementById('canvasTitle').textContent = 'Canvas not found';
      return;
    }

    code = item.code;
    document.getElementById('canvasTitle').textContent = item.title;
    document.title = item.title + ' — Interactive_UI_for_Gemini';
    const badge = document.getElementById('typeBadge');
    badge.textContent = item.type;
    badge.className = 'badge ' + item.type.toLowerCase();

    const editor = document.getElementById('codeEditor');
    editor.value = code;
    let debounce = null;
    editor.addEventListener('input', () => {
      code = editor.value;
      clearTimeout(debounce);
      debounce = setTimeout(render, 300);
    });

    document.getElementById('toggleEditorBtn').addEventListener('click', (ev) => {
      const pane = document.getElementById('editorPane');
      pane.classList.toggle('hidden');
      ev.currentTarget.classList.toggle('active', !pane.classList.contains('hidden'));
    });

    const vpBtn = document.getElementById('viewportBtn');
    vpBtn.textContent = viewport === 'mobile' ? 'Mobile' : 'Desktop';
    vpBtn.addEventListener('click', () => {
      viewport = viewport === 'mobile' ? 'desktop' : 'mobile';
      vpBtn.textContent = viewport === 'mobile' ? 'Mobile' : 'Desktop';
      render();
    });

    const bgBtn = document.getElementById('backdropBtn');
    bgBtn.textContent = 'BG: ' + backdrop;
    bgBtn.addEventListener('click', () => {
      backdrop = backdrop === 'obsidian' ? 'light' : backdrop === 'light' ? 'checkerboard' : 'obsidian';
      bgBtn.textContent = 'BG: ' + backdrop;
      render();
    });

    document.getElementById('replayBtn').addEventListener('click', render);
    document.getElementById('copyBtn').addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(code);
        showToast('Copied code');
      } catch (e) {
        showToast('Copy failed');
      }
    });
    document.getElementById('downloadBtn').addEventListener('click', () => {
      const mime = item.type === 'SVG' ? 'image/svg+xml;charset=utf-8' : 'text/html;charset=utf-8';
      IUFG.downloadTextFile(IUFG.slugifyFileName(item.title, item.type), code, mime);
    });

    render();
  }

  init();
})();
