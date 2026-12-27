/* Interactive_UI_for_Gemini — Content script for https://gemini.google.com/* */
(function () {
  'use strict';

  if (window.__iufgInstalled) return;
  window.__iufgInstalled = true;

  const IUFG = window.IUFG;
  const extApi = IUFG.extApi;

  let prefs = Object.assign({}, IUFG.DEFAULT_PREFS);
  let skills = IUFG.DEFAULT_SKILLS.slice();
  let artifacts = new Map();
  let seenKeys = new Set();
  let cardIndex = 0;
  let lastLenMap = new WeakMap();
  let stableTimeMap = new WeakMap();
  let retryTimer = null;
  let scanTimer = null;
  let dockEl = null;
  let dockExpanded = false;
  let modalBackdropEl = null;
  let lastProfile = null;
  let toastTimer = null;

  function showToast(msg) {
    let el = document.querySelector('.iufg-toast');
    if (!el) {
      el = document.createElement('div');
      el.className = 'iufg-toast';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      if (el && el.parentNode) el.parentNode.removeChild(el);
    }, 2600);
  }

  function applyPrefsToPage() {
    document.documentElement.classList.toggle('iufg-preview-only', !!prefs.previewOnly);
    if (prefs.mirrorWebAccent && lastProfile && lastProfile.detectedAccentHex) {
      document.documentElement.style.setProperty('--iufg-accent', lastProfile.detectedAccentHex);
    } else {
      document.documentElement.style.removeProperty('--iufg-accent');
    }
    renderDock();
  }

  function getArmedPrompt() {
    return skills
      .filter((s) => s.isArmedForAutoAttach)
      .map((s) => s.instructionPrompt)
      .filter(Boolean)
      .join('\n\n');
  }

  function findCodeBlocks() {
    const selectors = [
      'code-block pre code',
      '.code-block pre code',
      'code-block code',
      '.code-block code',
      'message-content pre code',
      'model-response pre code',
      'pre code',
      'code-block pre',
      '.code-block pre',
      'pre'
    ];
    const seen = new Set();
    const collected = [];
    let matchedSelector = 'none';
    for (const sel of selectors) {
      const nodes = document.querySelectorAll(sel);
      if (nodes && nodes.length > 0) {
        if (matchedSelector === 'none') matchedSelector = sel;
        for (const n of nodes) {
          const box = n.closest('code-block, .code-block, pre') || n;
          if (seen.has(box)) continue;
          seen.add(box);
          collected.push(n);
        }
      }
    }
    return { nodes: collected, selector: matchedSelector };
  }

  function findComposer() {
    const selectors = [
      'rich-textarea [contenteditable="true"]',
      'div.ql-editor[contenteditable="true"]',
      'div[contenteditable="true"][role="textbox"]',
      'textarea[aria-label]',
      'textarea'
    ];
    for (const sel of selectors) {
      const el = document.querySelector(sel);
      if (el) return { el, selector: sel };
    }
    return { el: null, selector: 'none' };
  }

  function detectCanvasType(codeEl, rawText) {
    const cls = (((codeEl && codeEl.className) || '') + ' ' + ((codeEl && codeEl.parentElement && codeEl.parentElement.className) || '')).toLowerCase();
    const lower = String(rawText || '').trim().toLowerCase();
    if (cls.includes('svg') || (lower.includes('<svg') && lower.includes('</svg>') && !lower.includes('<html'))) {
      return 'SVG';
    }
    if (
      cls.includes('html') ||
      lower.includes('<!doctype html') ||
      lower.includes('<html') ||
      (lower.includes('<style') && lower.includes('<')) ||
      (lower.includes('<canvas') && lower.includes('<script'))
    ) {
      return 'HTML';
    }
    const wrapper = codeEl ? codeEl.closest('code-block, .code-block') : null;
    if (wrapper) {
      const headerEl = wrapper.querySelector('.code-block-decoration, [class*="header"], span');
      const headerText = headerEl ? (headerEl.textContent || '').trim().toLowerCase() : '';
      if (headerText === 'svg') return 'SVG';
      if (headerText === 'html' || headerText === 'htm') return 'HTML';
    }
    return null;
  }

  function extractRawCode(codeEl) {
    return (codeEl.innerText || codeEl.textContent || '').replace(/\u00a0/g, ' ').trim();
  }

  function isBlockReady(type, raw, container) {
    const lower = raw.toLowerCase();
    if (type === 'SVG' && lower.includes('</svg>')) return true;
    if (type === 'HTML' && (lower.includes('</html>') || (lower.includes('</body>') && raw.length > 60))) return true;
    const now = Date.now();
    const prevLen = lastLenMap.get(container) || 0;
    if (raw.length !== prevLen) {
      lastLenMap.set(container, raw.length);
      stableTimeMap.set(container, now);
      return false;
    }
    const stableSince = stableTimeMap.get(container) || now;
    return raw.length >= 60 && now - stableSince >= 1500;
  }

  function findOutermostCodeWrapper(codeEl) {
    const best =
      codeEl.closest('code-block') ||
      codeEl.closest('.code-block') ||
      codeEl.closest('.formatted-code-block-internal-container');
    if (best && best.parentNode) return best;
    return codeEl.closest('pre') || codeEl.parentElement;
  }

  async function saveCanvasesToLibrary(items) {
    if (!items || items.length === 0) return;
    const existingData = await IUFG.storageGet([IUFG.STORAGE_KEYS.CANVASES]);
    const list = Array.isArray(existingData[IUFG.STORAGE_KEYS.CANVASES])
      ? existingData[IUFG.STORAGE_KEYS.CANVASES]
      : [];
    const byKey = new Map(list.map((c) => [c.key, c]));
    let changed = false;
    for (const item of items) {
      if (!byKey.has(item.key)) {
        byKey.set(item.key, Object.assign({ pinned: false, createdAt: Date.now() }, item));
        changed = true;
      }
    }
    if (changed) {
      const merged = Array.from(byKey.values())
        .sort((a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || (b.createdAt || 0) - (a.createdAt || 0))
        .slice(0, 200);
      await IUFG.storageSet({ [IUFG.STORAGE_KEYS.CANVASES]: merged });
    }
  }

  function cycleBackdrop(current) {
    if (current === 'obsidian') return 'light';
    if (current === 'light') return 'checkerboard';
    return 'obsidian';
  }

  function makeBtn(label, title, onClick, extraClass) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'iufg-btn' + (extraClass ? ' ' + extraClass : '');
    btn.textContent = label;
    if (title) btn.title = title;
    btn.addEventListener('click', (ev) => {
      ev.preventDefault();
      ev.stopPropagation();
      onClick(btn);
    });
    return btn;
  }

  function buildInlineCard(item, codeContainer) {
    let currentBackdrop = prefs.defaultBackdrop || 'obsidian';

    const card = document.createElement('div');
    card.className = 'iufg-inline-card';
    card.setAttribute('data-iufg-card-id', item.key);

    const head = document.createElement('div');
    head.className = 'iufg-card-head';

    const titleWrap = document.createElement('div');
    titleWrap.className = 'iufg-card-title-wrap';

    const badge = document.createElement('span');
    badge.className = 'iufg-badge ' + (item.type === 'SVG' ? 'iufg-badge-svg' : 'iufg-badge-html');
    badge.textContent = item.type;

    const titleEl = document.createElement('span');
    titleEl.className = 'iufg-card-title';
    titleEl.textContent = item.title;
    titleEl.title = item.title;

    titleWrap.appendChild(badge);
    titleWrap.appendChild(titleEl);

    const sandboxFrame = IUFG.createSandboxFrame({
      className: 'iufg-preview-frame',
      id: item.key,
      loading: 'eager'
    });
    const iframe = sandboxFrame.iframe;
    sandboxFrame.render(item.type, item.code, {
      backdrop: currentBackdrop,
      viewport: 'desktop',
      autoHeightId: item.key
    });

    const actions = document.createElement('div');
    actions.className = 'iufg-card-actions';

    actions.appendChild(
      makeBtn('Code', 'Toggle source code visibility', (btn) => {
        const isPeeking = codeContainer.getAttribute('data-iufg-peek') === 'true';
        codeContainer.setAttribute('data-iufg-peek', isPeeking ? 'false' : 'true');
        btn.textContent = isPeeking ? 'Code' : 'Hide';
        btn.classList.toggle('iufg-btn-active', !isPeeking);
      })
    );

    actions.appendChild(
      makeBtn('BG', 'Cycle preview backdrop (Obsidian / Light / Checkerboard)', () => {
        currentBackdrop = cycleBackdrop(currentBackdrop);
        sandboxFrame.render(item.type, item.code, {
          backdrop: currentBackdrop,
          viewport: 'desktop',
          autoHeightId: item.key
        });
      })
    );

    actions.appendChild(
      makeBtn('Save', 'Save canvas to Studio library', async () => {
        await saveCanvasesToLibrary([item]);
        showToast('Saved "' + item.title + '" to Canvases');
      })
    );

    actions.appendChild(
      makeBtn('DL', 'Download standalone file', () => {
        const mime = item.type === 'SVG' ? 'image/svg+xml;charset=utf-8' : 'text/html;charset=utf-8';
        IUFG.downloadTextFile(IUFG.slugifyFileName(item.title, item.type), item.code, mime);
      })
    );

    actions.appendChild(
      makeBtn('⤢', 'Open full-screen sandbox preview', () => {
        openFullscreenModal(item);
      }, 'iufg-btn-primary')
    );

    head.appendChild(titleWrap);
    head.appendChild(actions);
    card.appendChild(head);
    card.appendChild(iframe);
    return card;
  }

  function openFullscreenModal(item) {
    closeFullscreenModal();
    let code = item.code;
    let backdrop = prefs.defaultBackdrop || 'obsidian';
    let viewport = prefs.defaultViewport || 'desktop';
    let editorOpen = false;

    const overlay = document.createElement('div');
    overlay.className = 'iufg-modal-backdrop';

    const shell = document.createElement('div');
    shell.className = 'iufg-modal-shell';

    const bar = document.createElement('div');
    bar.className = 'iufg-modal-bar';

    const left = document.createElement('div');
    left.className = 'iufg-card-title-wrap';
    const badge = document.createElement('span');
    badge.className = 'iufg-badge ' + (item.type === 'SVG' ? 'iufg-badge-svg' : 'iufg-badge-html');
    badge.textContent = item.type;
    const titleEl = document.createElement('span');
    titleEl.className = 'iufg-card-title';
    titleEl.textContent = item.title;
    left.appendChild(badge);
    left.appendChild(titleEl);

    const body = document.createElement('div');
    body.className = 'iufg-modal-body';

    const editorPane = document.createElement('div');
    editorPane.className = 'iufg-modal-editor iufg-hidden';
    const textarea = document.createElement('textarea');
    textarea.value = code;
    textarea.spellcheck = false;
    editorPane.appendChild(textarea);

    const stage = document.createElement('div');
    stage.className = 'iufg-modal-stage' + (viewport === 'mobile' ? ' iufg-mobile-view' : '');
    const modalSandbox = IUFG.createSandboxFrame({ loading: 'eager' });
    stage.appendChild(modalSandbox.iframe);

    function reloadFrame() {
      modalSandbox.render(item.type, code, {
        backdrop,
        viewport
      });
      stage.classList.toggle('iufg-mobile-view', viewport === 'mobile');
    }

    let editDebounce = null;
    textarea.addEventListener('input', () => {
      code = textarea.value;
      clearTimeout(editDebounce);
      editDebounce = setTimeout(reloadFrame, 300);
    });

    const right = document.createElement('div');
    right.className = 'iufg-card-actions';

    right.appendChild(
      makeBtn('Edit Code', 'Toggle live code editor', (btn) => {
        editorOpen = !editorOpen;
        editorPane.classList.toggle('iufg-hidden', !editorOpen);
        btn.classList.toggle('iufg-btn-active', editorOpen);
      })
    );

    const vpBtn = makeBtn(viewport === 'mobile' ? 'Mobile' : 'Desktop', 'Toggle Desktop/Mobile viewport', (btn) => {
      viewport = viewport === 'mobile' ? 'desktop' : 'mobile';
      btn.textContent = viewport === 'mobile' ? 'Mobile' : 'Desktop';
      reloadFrame();
    });
    right.appendChild(vpBtn);

    const bgBtn = makeBtn('BG: ' + backdrop, 'Cycle backdrop', (btn) => {
      backdrop = cycleBackdrop(backdrop);
      btn.textContent = 'BG: ' + backdrop;
      reloadFrame();
    });
    right.appendChild(bgBtn);

    right.appendChild(
      makeBtn('Replay', 'Reload and replay animation', () => {
        reloadFrame();
      })
    );

    right.appendChild(
      makeBtn('Copy', 'Copy source code', async () => {
        try {
          await navigator.clipboard.writeText(code);
          showToast('Copied code to clipboard');
        } catch (e) {
          showToast('Copy failed — open Edit Code to copy manually');
        }
      })
    );

    right.appendChild(
      makeBtn('Download', 'Download standalone file', () => {
        const mime = item.type === 'SVG' ? 'image/svg+xml;charset=utf-8' : 'text/html;charset=utf-8';
        IUFG.downloadTextFile(IUFG.slugifyFileName(item.title, item.type), code, mime);
      })
    );

    right.appendChild(
      makeBtn('Close', 'Close preview (Esc)', () => {
        closeFullscreenModal();
      }, 'iufg-btn-primary')
    );

    bar.appendChild(left);
    bar.appendChild(right);
    body.appendChild(editorPane);
    body.appendChild(stage);
    shell.appendChild(bar);
    shell.appendChild(body);
    overlay.appendChild(shell);

    overlay.addEventListener('click', (ev) => {
      if (ev.target === overlay) closeFullscreenModal();
    });

    document.body.appendChild(overlay);
    modalBackdropEl = overlay;
    reloadFrame();
  }

  function closeFullscreenModal() {
    if (modalBackdropEl && modalBackdropEl.parentNode) {
      modalBackdropEl.parentNode.removeChild(modalBackdropEl);
    }
    modalBackdropEl = null;
  }

  function scanPage() {
    const result = findCodeBlocks();
    const nodes = result.nodes;
    const newlyFound = [];
    let needsRetry = false;

    for (const codeEl of nodes) {
      const raw = extractRawCode(codeEl);
      if (raw.length < 28) continue;
      const type = detectCanvasType(codeEl, raw);
      if (!type) continue;
      const container = findOutermostCodeWrapper(codeEl);
      if (!container || !container.parentNode) continue;

      if (!isBlockReady(type, raw, container)) {
        needsRetry = true;
        continue;
      }

      const key = IUFG.makeCanvasKey(type, raw);
      const nextSib = container.nextElementSibling;
      if (nextSib && nextSib.getAttribute && nextSib.getAttribute('data-iufg-card-id') === key) {
        continue;
      }
      if (nextSib && nextSib.classList && nextSib.classList.contains('iufg-inline-card')) {
        nextSib.parentNode.removeChild(nextSib);
      }

      cardIndex += 1;
      const title = IUFG.inferTitle(raw, type, cardIndex);
      const item = { key, title, type, code: raw, url: location.href, createdAt: Date.now(), pinned: false };
      artifacts.set(key, item);

      container.setAttribute('data-iufg-has-card', 'true');
      if (container.getAttribute('data-iufg-peek') !== 'true') {
        container.setAttribute('data-iufg-peek', 'false');
      }

      try {
        const card = buildInlineCard(item, container);
        container.parentNode.insertBefore(card, container.nextSibling);
      } catch (e) {}

      if (!seenKeys.has(key)) {
        seenKeys.add(key);
        newlyFound.push(item);
      }
    }

    if (needsRetry) {
      clearTimeout(retryTimer);
      retryTimer = setTimeout(scanPage, 1600);
    }

    if (newlyFound.length > 0) {
      saveCanvasesToLibrary(newlyFound);
    }
    renderDock();
  }

  function injectSkill(promptText) {
    const res = findComposer();
    const el = res.el;
    if (!el || !promptText) return false;
    try {
      el.focus();
      if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
        const current = (el.value || '').trim();
        if (current.includes(promptText.slice(0, 32))) return true;
        el.value = current.length > 0 ? promptText + '\n\n' + current : promptText + '\n\n';
        el.dispatchEvent(new Event('input', { bubbles: true }));
        el.dispatchEvent(new Event('change', { bubbles: true }));
        return true;
      }
      const existing = (el.innerText || el.textContent || '').trim();
      if (existing.includes(promptText.slice(0, 32))) return true;
      const toInsert = promptText + '\n\n';
      const ok = document.execCommand && document.execCommand('insertText', false, toInsert);
      if (!ok) {
        el.textContent = toInsert + existing;
        el.dispatchEvent(new InputEvent('input', { bubbles: true, data: toInsert }));
      }
      return true;
    } catch (e) {
      return false;
    }
  }

  function captureWebUiProfile() {
    try {
      const bodyStyle = getComputedStyle(document.body || document.documentElement);
      const bgRaw = bodyStyle.backgroundColor || 'rgb(10,13,20)';
      const toHex = (rgb) => {
        const m = String(rgb || '').match(/\d+/g);
        if (!m || m.length < 3) return '#0A0D14';
        return '#' + [m[0], m[1], m[2]].map((n) => parseInt(n, 10).toString(16).padStart(2, '0')).join('').toUpperCase();
      };
      const lum = (rgb) => {
        const m = String(rgb || '').match(/\d+/g);
        if (!m || m.length < 3) return 0.1;
        return (0.299 * parseInt(m[0], 10) + 0.587 * parseInt(m[1], 10) + 0.114 * parseInt(m[2], 10)) / 255;
      };
      const accentEl = document.querySelector('a, button[aria-label*="Send" i], [class*="send"]');
      const accentRaw = accentEl ? getComputedStyle(accentEl).color : 'rgb(79,209,255)';
      const composer = findComposer();
      const codes = findCodeBlocks();
      const detectedTheme = lum(bgRaw) > 0.5 ? 'light' : 'dark';
      const detectedBgHex = toHex(bgRaw);
      const detectedAccentHex = toHex(accentRaw);
      const sig = [detectedTheme, detectedBgHex, detectedAccentHex, composer.selector, codes.selector].join('|');
      lastProfile = {
        versionHash: IUFG.hashText(sig),
        detectedTheme,
        detectedBgHex,
        detectedAccentHex,
        composerSelector: composer.selector,
        codeBlockSelector: codes.selector,
        updatedAt: Date.now()
      };
      IUFG.storageSet({ [IUFG.STORAGE_KEYS.WEB_PROFILE]: lastProfile });
      applyPrefsToPage();
      return lastProfile;
    } catch (e) {
      return null;
    }
  }

  async function captureSnapshot() {
    const msgs = [];
    const nodes = document.querySelectorAll('user-query, model-response, [data-message-author-role]');
    for (const n of nodes) {
      const tag = (n.tagName || '').toLowerCase();
      const roleAttr = (n.getAttribute && n.getAttribute('data-message-author-role')) || '';
      const role = tag.includes('user') || roleAttr === 'user' ? 'USER' : 'MODEL';
      const text = (n.innerText || '').trim();
      if (text.length > 0 && text.length < 25000) {
        msgs.push({ role, text });
      }
    }
    const canvases = Array.from(artifacts.values());
    let title = (document.title || 'Gemini Chat').replace(/\s*-\s*Google Gemini$/i, '').trim() || 'Gemini Chat';
    if (msgs.length > 0 && title === 'Gemini Chat') {
      title = msgs[0].text.slice(0, 48);
    }
    const snapshot = {
      id: 'snap_' + Date.now() + '_' + Math.random().toString(36).slice(2, 7),
      title,
      url: location.href,
      createdAt: Date.now(),
      messages: msgs.slice(0, 150),
      canvases
    };
    const data = await IUFG.storageGet([IUFG.STORAGE_KEYS.SNAPSHOTS]);
    const list = Array.isArray(data[IUFG.STORAGE_KEYS.SNAPSHOTS]) ? data[IUFG.STORAGE_KEYS.SNAPSHOTS] : [];
    list.unshift(snapshot);
    await IUFG.storageSet({ [IUFG.STORAGE_KEYS.SNAPSHOTS]: list.slice(0, 60) });
    showToast('Saved snapshot: ' + title + ' (' + canvases.length + ' canvases)');
    return snapshot;
  }

  function renderDock() {
    if (!prefs.showFloatingDock) {
      if (dockEl && dockEl.parentNode) dockEl.parentNode.removeChild(dockEl);
      dockEl = null;
      return;
    }
    if (!document.body) return;
    if (!dockEl) {
      dockEl = document.createElement('div');
      dockEl.className = 'iufg-dock';
      document.body.appendChild(dockEl);
    }
    dockEl.textContent = '';

    const panel = document.createElement('div');
    panel.className = 'iufg-dock-panel' + (dockExpanded ? '' : ' iufg-hidden');

    const previewChip = document.createElement('button');
    previewChip.type = 'button';
    previewChip.className = 'iufg-dock-chip' + (prefs.previewOnly ? ' iufg-on' : '');
    previewChip.textContent = prefs.previewOnly ? 'Preview Only ✓' : 'Code & Preview';
    previewChip.addEventListener('click', async () => {
      prefs.previewOnly = !prefs.previewOnly;
      await IUFG.storageSet({ [IUFG.STORAGE_KEYS.PREFS]: prefs });
      applyPrefsToPage();
    });
    panel.appendChild(previewChip);

    const armedCount = skills.filter((s) => s.isArmedForAutoAttach).length;
    const autoChip = document.createElement('button');
    autoChip.type = 'button';
    autoChip.className = 'iufg-dock-chip' + (prefs.autoAttachEnabled ? ' iufg-on' : '');
    autoChip.textContent = prefs.autoAttachEnabled ? `Auto (${armedCount})` : 'Auto Off';
    autoChip.addEventListener('click', async () => {
      prefs.autoAttachEnabled = !prefs.autoAttachEnabled;
      await IUFG.storageSet({ [IUFG.STORAGE_KEYS.PREFS]: prefs });
      applyPrefsToPage();
    });
    panel.appendChild(autoChip);

    skills.slice(0, 6).forEach((s) => {
      const chip = document.createElement('button');
      chip.type = 'button';
      chip.className = 'iufg-dock-chip' + (s.isArmedForAutoAttach && prefs.autoAttachEnabled ? ' iufg-on' : '');
      chip.textContent = s.shortChipLabel;
      chip.title = 'Inject skill: ' + s.name;
      chip.addEventListener('click', () => {
        const ok = injectSkill(s.instructionPrompt);
        showToast(ok ? 'Injected "' + s.shortChipLabel + '"' : 'Composer not found on page');
      });
      panel.appendChild(chip);
    });

    const snapBtn = document.createElement('button');
    snapBtn.type = 'button';
    snapBtn.className = 'iufg-dock-chip';
    snapBtn.textContent = 'Snapshot';
    snapBtn.addEventListener('click', () => captureSnapshot());
    panel.appendChild(snapBtn);

    const scanBtn = document.createElement('button');
    scanBtn.type = 'button';
    scanBtn.className = 'iufg-dock-chip';
    scanBtn.textContent = 'Scan';
    scanBtn.addEventListener('click', () => {
      scanPage();
      showToast('Scanned page (' + artifacts.size + ' canvases)');
    });
    panel.appendChild(scanBtn);

    const trigger = document.createElement('button');
    trigger.type = 'button';
    trigger.className = 'iufg-dock-trigger';
    const dot = document.createElement('span');
    dot.className = 'iufg-dot';
    const label = document.createElement('span');
    label.textContent = 'Studio';
    trigger.appendChild(dot);
    trigger.appendChild(label);
    if (artifacts.size > 0) {
      const count = document.createElement('span');
      count.className = 'iufg-count-badge';
      count.textContent = String(artifacts.size);
      trigger.appendChild(count);
    }
    trigger.addEventListener('click', () => {
      dockExpanded = !dockExpanded;
      panel.classList.toggle('iufg-hidden', !dockExpanded);
    });

    dockEl.appendChild(panel);
    dockEl.appendChild(trigger);
  }

  window.addEventListener('message', (ev) => {
    const d = ev && ev.data;
    if (!d || d.type !== 'prism_resize' || !d.id) return;
    const frame = document.querySelector(`iframe[data-iufg-frame-id="${CSS.escape(d.id)}"]`);
    if (!frame) return;
    const clamped = Math.max(140, Math.min(540, Math.round(Number(d.height) || 280) + 14));
    frame.style.height = clamped + 'px';
  });

  document.addEventListener('keydown', (ev) => {
    if (ev.key === 'Escape' && modalBackdropEl) {
      closeFullscreenModal();
      return;
    }
    if (ev.key === 'Enter' && !ev.shiftKey && prefs.autoAttachEnabled) {
      const prompt = getArmedPrompt();
      if (!prompt) return;
      const composer = findComposer();
      if (composer.el && (ev.target === composer.el || composer.el.contains(ev.target))) {
        injectSkill(prompt);
      }
    }
  }, true);

  document.addEventListener('click', (ev) => {
    if (!prefs.autoAttachEnabled) return;
    const prompt = getArmedPrompt();
    if (!prompt) return;
    const btn = ev.target && ev.target.closest
      ? ev.target.closest('button[aria-label*="Send" i], button.send-button, [data-test-id*="send" i]')
      : null;
    if (btn) injectSkill(prompt);
  }, true);

  extApi.storage.onChanged.addListener((changes, area) => {
    if (area !== 'local') return;
    if (changes[IUFG.STORAGE_KEYS.PREFS]) {
      prefs = Object.assign({}, IUFG.DEFAULT_PREFS, changes[IUFG.STORAGE_KEYS.PREFS].newValue || {});
      applyPrefsToPage();
    }
    if (changes[IUFG.STORAGE_KEYS.SKILLS]) {
      skills = Array.isArray(changes[IUFG.STORAGE_KEYS.SKILLS].newValue)
        ? changes[IUFG.STORAGE_KEYS.SKILLS].newValue
        : IUFG.DEFAULT_SKILLS.slice();
      renderDock();
    }
  });

  extApi.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
    if (!msg || !msg.type) return;
    if (msg.type === 'IUFG_GET_STATUS') {
      sendResponse({
        ok: true,
        url: location.href,
        canvasCount: artifacts.size,
        canvases: Array.from(artifacts.values()),
        profile: lastProfile
      });
      return true;
    }
    if (msg.type === 'IUFG_SCAN_NOW') {
      scanPage();
      sendResponse({ ok: true, canvasCount: artifacts.size });
      return true;
    }
    if (msg.type === 'IUFG_INJECT_SKILL') {
      const ok = injectSkill(msg.prompt || '');
      if (ok) showToast('Injected "' + (msg.label || 'Skill') + '"');
      sendResponse({ ok });
      return true;
    }
    if (msg.type === 'IUFG_TAKE_SNAPSHOT') {
      captureSnapshot().then((snapshot) => sendResponse({ ok: true, snapshot }));
      return true;
    }
    if (msg.type === 'IUFG_OPEN_CANVAS_MODAL' && msg.item) {
      openFullscreenModal(msg.item);
      sendResponse({ ok: true });
      return true;
    }
  });

  async function init() {
    const state = await IUFG.loadAllState();
    prefs = state.prefs;
    skills = state.skills;
    lastProfile = state.webProfile;
    applyPrefsToPage();
    scanPage();
    setTimeout(captureWebUiProfile, 1400);

    const observer = new MutationObserver(() => {
      clearTimeout(scanTimer);
      scanTimer = setTimeout(scanPage, 450);
    });
    observer.observe(document.documentElement || document.body, { childList: true, subtree: true });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init, { once: true });
  } else {
    init();
  }
})();
