/* Shared defaults, helpers, parser, and sandbox HTML builder for Interactive_UI_for_Gemini */
(function (root) {
  'use strict';

  const extApi = typeof browser !== 'undefined' ? browser : chrome;

  const STORAGE_KEYS = {
    PREFS: 'iufg_prefs',
    SKILLS: 'iufg_skills',
    CANVASES: 'iufg_canvases',
    SNAPSHOTS: 'iufg_snapshots',
    WEB_PROFILE: 'iufg_web_profile'
  };

  const DEFAULT_PREFS = {
    previewOnly: false,
    autoAttachEnabled: true,
    showFloatingDock: true,
    mirrorWebAccent: false,
    defaultBackdrop: 'obsidian', // 'obsidian' | 'light' | 'checkerboard'
    defaultViewport: 'desktop'   // 'desktop' | 'mobile'
  };

  const DEFAULT_SKILLS = [
    {
      id: 'builtin_multi_canvas',
      name: 'Multi-Canvas Bundle',
      shortChipLabel: 'Multi-Canvas',
      category: 'Multi-Canvas',
      instructionPrompt:
        'Whenever helpful, respond with 2 or more separate interactive canvases. Output each canvas inside its own fenced ```html or ```svg code block starting with a comment header: <!-- canvas: Short Title | HTML --> or <!-- canvas: Short Title | SVG -->. Make every HTML canvas completely self-contained with inline CSS/JS and a clean dark-friendly layout.',
      isArmedForAutoAttach: true,
      isBuiltIn: true,
      sortOrder: 1
    },
    {
      id: 'builtin_html_app',
      name: 'Interactive HTML App',
      shortChipLabel: 'HTML App',
      category: 'HTML',
      instructionPrompt:
        'Build the result as a single self-contained ```html document with inline CSS and JavaScript, no external CDN links, responsive mobile-friendly sizing, smooth micro-interactions, and a modern dark studio palette (#0A0D14 background, #EEF2FA text, #4FD1FF accent). Start with <!-- canvas: App Title | HTML -->.',
      isArmedForAutoAttach: false,
      isBuiltIn: true,
      sortOrder: 2
    },
    {
      id: 'builtin_anim_svg',
      name: 'Animated SVG Art',
      shortChipLabel: 'Anim SVG',
      category: 'SVG',
      instructionPrompt:
        'Create a crisp, scalable animated graphic inside a single ```svg code block with an explicit viewBox, harmonious colors, and smooth CSS @keyframes or SMIL <animate>/<animateTransform> animations. Start with <!-- canvas: Artwork Title | SVG -->.',
      isArmedForAutoAttach: false,
      isBuiltIn: true,
      sortOrder: 3
    },
    {
      id: 'builtin_data_viz',
      name: 'Data Visualizer',
      shortChipLabel: 'Data Viz',
      category: 'Data Viz',
      instructionPrompt:
        'Visualize the concepts or numbers as an interactive self-contained ```html dashboard or chart using pure SVG/Canvas and vanilla JavaScript (hover/tap tooltips, filter toggles, animated transitions, zero external libraries). Start with <!-- canvas: Chart Title | HTML -->.',
      isArmedForAutoAttach: false,
      isBuiltIn: true,
      sortOrder: 4
    },
    {
      id: 'builtin_motion',
      name: 'Looping Motion Scene',
      shortChipLabel: 'Motion',
      category: 'Motion',
      instructionPrompt:
        'Design a seamless looping non-interactive visual animation (either pure ```svg or self-contained ```html with CSS/Canvas) suited for full-screen playback. Focus on elegant timing curves, layered depth, and lighting. Start with <!-- canvas: Scene Title | type -->.',
      isArmedForAutoAttach: false,
      isBuiltIn: true,
      sortOrder: 5
    },
    {
      id: 'builtin_ui_mock',
      name: 'UI Prototype',
      shortChipLabel: 'UI Mock',
      category: 'HTML',
      instructionPrompt:
        'Create a polished interactive UI prototype inside a single self-contained ```html block using inline CSS and lightweight JS for clickable tabs, toggles, or modals. Keep typography crisp and spacing generous. Start with <!-- canvas: Prototype Name | HTML -->.',
      isArmedForAutoAttach: false,
      isBuiltIn: true,
      sortOrder: 6
    }
  ];

  function hashText(str) {
    let h = 2166136261;
    const s = String(str || '');
    for (let i = 0; i < s.length; i++) {
      h ^= s.charCodeAt(i);
      h += (h << 1) + (h << 4) + (h << 7) + (h << 8) + (h << 24);
    }
    return (h >>> 0).toString(16);
  }

  function makeCanvasKey(type, code) {
    return String(type || 'HTML').toUpperCase() + '_' + hashText(String(code || '').trim().replace(/\s+/g, ' '));
  }

  function inferTitle(code, type, index) {
    const headerMatch = code.match(/<!--\s*canvas\s*:\s*([^|\-]+?)(?:\s*\|\s*(?:html|svg))?\s*-->/i);
    if (headerMatch && headerMatch[1]) return headerMatch[1].trim().slice(0, 60);
    const titleMatch = code.match(/<title[^>]*>([^<]+)<\/title>/i);
    if (titleMatch && titleMatch[1]) return titleMatch[1].trim().slice(0, 60);
    return type === 'SVG' ? 'SVG Canvas #' + (index || 1) : 'Interactive Canvas #' + (index || 1);
  }

  function detectTypeFromText(langHint, body) {
    const hint = String(langHint || '').toLowerCase();
    const lower = String(body || '').trim().toLowerCase();
    if (hint === 'svg') return 'SVG';
    if (hint === 'html' || hint === 'htm') return 'HTML';
    if (lower.startsWith('<svg') || (lower.includes('<svg') && lower.includes('</svg>') && !lower.includes('<html'))) {
      return 'SVG';
    }
    if (lower.includes('<!doctype html') || lower.includes('<html') || lower.includes('<div') || lower.includes('<canvas') || lower.includes('<style')) {
      return 'HTML';
    }
    return null;
  }

  function extractCanvasesFromText(raw) {
    const trimmed = String(raw || '').trim();
    if (!trimmed) return [];
    const results = [];
    const fencedRe = /```(html|svg|xml|htm)?\s*\n([\s\S]*?)```/gi;
    let m;
    let idx = 0;
    while ((m = fencedRe.exec(trimmed)) !== null) {
      idx += 1;
      const body = (m[2] || '').trim();
      const type = detectTypeFromText(m[1], body);
      if (!type || body.length < 16) continue;
      results.push({
        key: makeCanvasKey(type, body),
        title: inferTitle(body, type, idx),
        type,
        code: body,
        url: 'pasted://manual',
        createdAt: Date.now(),
        pinned: false
      });
    }
    if (results.length > 0) return results;

    const lower = trimmed.toLowerCase();
    if (lower.includes('<!doctype html') || lower.includes('<html') || lower.includes('<body') || lower.includes('<script')) {
      return [{
        key: makeCanvasKey('HTML', trimmed),
        title: inferTitle(trimmed, 'HTML', 1),
        type: 'HTML',
        code: trimmed,
        url: 'pasted://manual',
        createdAt: Date.now(),
        pinned: false
      }];
    }

    const svgRe = /<svg[\s\S]*?<\/svg>/gi;
    const svgMatches = trimmed.match(svgRe);
    if (svgMatches && svgMatches.length > 0) {
      return svgMatches.map((svg, i) => ({
        key: makeCanvasKey('SVG', svg),
        title: inferTitle(svg, 'SVG', i + 1),
        type: 'SVG',
        code: svg.trim(),
        url: 'pasted://manual',
        createdAt: Date.now(),
        pinned: false
      }));
    }

    if (trimmed.includes('<') && trimmed.includes('>')) {
      return [{
        key: makeCanvasKey('HTML', trimmed),
        title: inferTitle(trimmed, 'HTML', 1),
        type: 'HTML',
        code: trimmed,
        url: 'pasted://manual',
        createdAt: Date.now(),
        pinned: false
      }];
    }
    return [];
  }

  function backdropCss(backdrop) {
    if (backdrop === 'light') {
      return 'background:#F8FAFC;color:#0F172A;';
    }
    if (backdrop === 'checkerboard') {
      return [
        'background-color:#131926;',
        'background-image:linear-gradient(45deg,#1C2538 25%,transparent 25%),',
        'linear-gradient(-45deg,#1C2538 25%,transparent 25%),',
        'linear-gradient(45deg,transparent 75%,#1C2538 75%),',
        'linear-gradient(-45deg,transparent 75%,#1C2538 75%);',
        'background-size:20px 20px;',
        'background-position:0 0,0 10px,10px -10px,-10px 0;',
        'color:#EEF2FA;'
      ].join('');
    }
    return 'background:#0A0D14;color:#EEF2FA;';
  }

  function buildSandboxedDoc(type, sourceCode, options) {
    const opts = options || {};
    const backdrop = opts.backdrop || 'obsidian';
    const mobileViewport = opts.viewport === 'mobile';
    const autoHeightId = opts.autoHeightId ? String(opts.autoHeightId).replace(/['"\\]/g, '') : '';
    const bgCss = backdropCss(backdrop);
    const viewportMeta = mobileViewport
      ? '<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=3.0">'
      : '<meta name="viewport" content="width=1024,initial-scale=1.0">';

    const autoHeightScript = autoHeightId
      ? `<script>(function(){var id='${autoHeightId}',lastH=0;function sendH(){try{var b=document.body,d=document.documentElement;var h=Math.max(b?b.scrollHeight:0,b?b.offsetHeight:0,d?d.scrollHeight:0);if(h>40&&Math.abs(h-lastH)>4){lastH=h;parent.postMessage({type:'prism_resize',id:id,height:h},'*');}}catch(e){}}window.addEventListener('load',function(){sendH();setTimeout(sendH,250);setTimeout(sendH,800);});if(window.ResizeObserver){try{new ResizeObserver(sendH).observe(document.documentElement);}catch(e){}}setTimeout(sendH,80);})();</script>`
      : '';

    const inlineOverrideCss = autoHeightId
      ? '<style>html,body{min-height:0!important;height:auto!important;overflow-x:hidden;}</style>'
      : '';

    const trimmed = String(sourceCode || '').trim();
    const isSvg = String(type || '').toUpperCase() === 'SVG' ||
      (trimmed.toLowerCase().startsWith('<svg') && !trimmed.toLowerCase().includes('<html'));

    if (isSvg) {
      return `<!DOCTYPE html><html><head><meta charset="utf-8">${viewportMeta}<style>html,body{margin:0;padding:16px;min-height:100%;box-sizing:border-box;display:flex;align-items:center;justify-content:center;${bgCss}overflow:auto;}svg{max-width:100%;max-height:100%;width:auto;height:auto;display:block;}</style>${inlineOverrideCss}</head><body>${trimmed}${autoHeightScript}</body></html>`;
    }

    const lower = trimmed.toLowerCase();
    if (lower.includes('<!doctype html') || lower.includes('<html')) {
      let doc = trimmed;
      if (!lower.includes('name="viewport"') && lower.includes('<head')) {
        doc = doc.replace(/<head[^>]*>/i, (m) => m + '\n' + viewportMeta);
      }
      if (inlineOverrideCss && /<\/head>/i.test(doc)) {
        doc = doc.replace(/<\/head>/i, inlineOverrideCss + '\n</head>');
      }
      if (autoHeightScript) {
        if (/<\/body>/i.test(doc)) {
          doc = doc.replace(/<\/body>/i, autoHeightScript + '\n</body>');
        } else {
          doc += '\n' + autoHeightScript;
        }
      }
      return doc;
    }

    return `<!DOCTYPE html><html><head><meta charset="utf-8">${viewportMeta}<style>html,body{margin:0;padding:16px;box-sizing:border-box;font-family:system-ui,-apple-system,sans-serif;${bgCss}}</style>${inlineOverrideCss}</head><body>${trimmed}${autoHeightScript}</body></html>`;
  }

  function storageGet(keys) {
    return new Promise((resolve) => {
      try {
        const res = extApi.storage.local.get(keys, (data) => {
          resolve(data || {});
        });
        if (res && typeof res.then === 'function') {
          res.then((d) => resolve(d || {})).catch(() => resolve({}));
        }
      } catch (e) {
        resolve({});
      }
    });
  }

  function storageSet(obj) {
    return new Promise((resolve) => {
      try {
        const res = extApi.storage.local.set(obj, () => resolve(true));
        if (res && typeof res.then === 'function') {
          res.then(() => resolve(true)).catch(() => resolve(false));
        }
      } catch (e) {
        resolve(false);
      }
    });
  }

  function slugifyFileName(title, type) {
    const slug = String(title || 'canvas')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '') || 'interactive_canvas';
    const ext = String(type || '').toUpperCase() === 'SVG' ? 'svg' : 'html';
    return `${slug}.${ext}`;
  }

  function downloadTextFile(filename, content, mimeType) {
    const blob = new Blob([content], { type: mimeType || 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    setTimeout(() => {
      a.remove();
      URL.revokeObjectURL(url);
    }, 1000);
  }

  async function loadAllState() {
    const data = await storageGet(Object.values(STORAGE_KEYS));
    const prefs = Object.assign({}, DEFAULT_PREFS, data[STORAGE_KEYS.PREFS] || {});
    let skills = Array.isArray(data[STORAGE_KEYS.SKILLS]) && data[STORAGE_KEYS.SKILLS].length > 0
      ? data[STORAGE_KEYS.SKILLS]
      : DEFAULT_SKILLS.map((s) => Object.assign({}, s));
    if (!Array.isArray(data[STORAGE_KEYS.SKILLS]) || data[STORAGE_KEYS.SKILLS].length === 0) {
      await storageSet({ [STORAGE_KEYS.SKILLS]: skills });
    }
    const canvases = Array.isArray(data[STORAGE_KEYS.CANVASES]) ? data[STORAGE_KEYS.CANVASES] : [];
    const snapshots = Array.isArray(data[STORAGE_KEYS.SNAPSHOTS]) ? data[STORAGE_KEYS.SNAPSHOTS] : [];
    const webProfile = data[STORAGE_KEYS.WEB_PROFILE] || null;
    return { prefs, skills, canvases, snapshots, webProfile };
  }

  function createSandboxFrame(options) {
    const opts = options || {};
    const iframe = document.createElement('iframe');
    if (opts.className) iframe.className = opts.className;
    if (opts.id) iframe.setAttribute('data-iufg-frame-id', opts.id);
    iframe.setAttribute('loading', opts.loading || 'eager');
    iframe.setAttribute('sandbox', 'allow-scripts');
    // Double-sandboxed: outer frame loads sandbox.html (no chrome.* APIs, opaque origin),
    // inner frame runs untrusted HTML/SVG with sandbox="allow-scripts" (no allow-same-origin).
    // Fully isolated from gemini.google.com's CSP, Trusted Types, cookies, and extension APIs.
    const sandboxUrl = extApi.runtime.getURL('sandbox.html');
    let ready = false;
    let pendingPayload = null;

    function postRender() {
      if (!pendingPayload || !iframe.contentWindow) return;
      try {
        iframe.contentWindow.postMessage(pendingPayload, '*');
      } catch (e) {}
    }

    iframe.addEventListener('load', () => {
      ready = true;
      postRender();
    });

    window.addEventListener('message', (ev) => {
      if (ev.source === iframe.contentWindow && ev.data && ev.data.type === 'iufg_sandbox_ready') {
        ready = true;
        postRender();
      }
    });

    iframe.src = sandboxUrl;

    return {
      iframe,
      render(type, sourceCode, renderOpts) {
        const html = buildSandboxedDoc(type, sourceCode, renderOpts);
        pendingPayload = {
          type: 'iufg_render',
          id: (renderOpts && renderOpts.autoHeightId) || opts.id || '',
          html
        };
        if (ready) {
          postRender();
        }
      }
    };
  }

  root.IUFG = {
    extApi,
    STORAGE_KEYS,
    DEFAULT_PREFS,
    DEFAULT_SKILLS,
    hashText,
    makeCanvasKey,
    inferTitle,
    extractCanvasesFromText,
    buildSandboxedDoc,
    createSandboxFrame,
    storageGet,
    storageSet,
    loadAllState,
    slugifyFileName,
    downloadTextFile
  };
})(typeof globalThis !== 'undefined' ? globalThis : window);
