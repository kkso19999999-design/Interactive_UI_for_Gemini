/* Interactive_UI_for_Gemini — Studio UI logic */
(function () {
  'use strict';

  const IUFG = window.IUFG;
  const extApi = IUFG.extApi;

  let state = {
    prefs: Object.assign({}, IUFG.DEFAULT_PREFS),
    skills: [],
    canvases: [],
    snapshots: [],
    webProfile: null,
    liveTab: null,
    liveStatus: null,
    selectedSnapshotId: null,
    editingSkillId: null
  };

  let toastTimer = null;
  function showToast(msg) {
    const el = document.getElementById('toast');
    if (!el) return;
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 2400);
  }

  function el(tag, attrs, children) {
    const node = document.createElement(tag);
    if (attrs) {
      Object.keys(attrs).forEach((k) => {
        if (k === 'class') node.className = attrs[k];
        else if (k === 'text') node.textContent = attrs[k];
        else if (k === 'checked') node.checked = !!attrs[k];
        else if (k === 'value') node.value = attrs[k];
        else if (k.startsWith('on') && typeof attrs[k] === 'function') {
          node.addEventListener(k.slice(2).toLowerCase(), attrs[k]);
        } else {
          node.setAttribute(k, attrs[k]);
        }
      });
    }
    (children || []).forEach((c) => {
      if (c == null) return;
      node.appendChild(typeof c === 'string' ? document.createTextNode(c) : c);
    });
    return node;
  }

  function getActiveTab() {
    return new Promise((resolve) => {
      try {
        const res = extApi.tabs.query({ active: true, currentWindow: true }, (tabs) => {
          resolve(tabs && tabs[0] ? tabs[0] : null);
        });
        if (res && typeof res.then === 'function') {
          res.then((tabs) => resolve(tabs && tabs[0] ? tabs[0] : null)).catch(() => resolve(null));
        }
      } catch (e) {
        resolve(null);
      }
    });
  }

  function sendToTab(tabId, message) {
    return new Promise((resolve) => {
      try {
        const res = extApi.tabs.sendMessage(tabId, message, (resp) => {
          if (extApi.runtime.lastError) {
            resolve(null);
            return;
          }
          resolve(resp || null);
        });
        if (res && typeof res.then === 'function') {
          res.then((resp) => resolve(resp || null)).catch(() => resolve(null));
        }
      } catch (e) {
        resolve(null);
      }
    });
  }

  async function refreshLiveTabStatus() {
    const tab = await getActiveTab();
    state.liveTab = tab;
    if (tab && tab.url && tab.url.startsWith('https://gemini.google.com')) {
      state.liveStatus = await sendToTab(tab.id, { type: 'IUFG_GET_STATUS' });
    } else {
      state.liveStatus = null;
    }
    updateHeader();
  }

  function updateHeader() {
    const status = document.getElementById('syncStatus');
    const count = document.getElementById('canvasCount');
    if (count) count.textContent = String(state.canvases.length);
    if (!status) return;
    status.textContent = '';
    const dot = el('span', { class: state.liveStatus ? 'dot' : 'dot idle' });
    const text = state.liveStatus
      ? `Connected · ${state.liveStatus.canvasCount} live · ${state.webProfile ? state.webProfile.detectedTheme : 'synced'}`
      : state.webProfile
        ? `Last UI ${state.webProfile.versionHash.slice(0, 5)} · open gemini.google.com`
        : 'Open gemini.google.com for live sync';
    status.appendChild(dot);
    status.appendChild(el('span', { text }));
  }

  async function savePrefs(patch) {
    state.prefs = Object.assign({}, state.prefs, patch);
    await IUFG.storageSet({ [IUFG.STORAGE_KEYS.PREFS]: state.prefs });
    renderAll();
  }

  async function saveSkills(nextSkills) {
    state.skills = nextSkills;
    await IUFG.storageSet({ [IUFG.STORAGE_KEYS.SKILLS]: nextSkills });
    renderAll();
  }

  async function saveCanvases(nextCanvases) {
    state.canvases = nextCanvases;
    await IUFG.storageSet({ [IUFG.STORAGE_KEYS.CANVASES]: nextCanvases });
    updateHeader();
    renderCanvases();
  }

  async function saveSnapshots(nextSnapshots) {
    state.snapshots = nextSnapshots;
    await IUFG.storageSet({ [IUFG.STORAGE_KEYS.SNAPSHOTS]: nextSnapshots });
    renderOffline();
  }

  function openCanvasInViewer(canvasItem) {
    const url = extApi.runtime.getURL('viewer.html?key=' + encodeURIComponent(canvasItem.key));
    if (state.liveTab && state.liveTab.url && state.liveTab.url.startsWith('https://gemini.google.com')) {
      sendToTab(state.liveTab.id, { type: 'IUFG_OPEN_CANVAS_MODAL', item: canvasItem }).then((r) => {
        if (!r) {
          extApi.tabs.create({ url });
        }
      });
    } else {
      extApi.tabs.create({ url });
    }
  }

  function renderLive() {
    const root = document.getElementById('tab-live');
    root.textContent = '';
    const onGemini = !!(state.liveTab && state.liveTab.url && state.liveTab.url.startsWith('https://gemini.google.com'));

    if (!onGemini) {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('h2', { text: 'Gemini tab not active' }),
          el('div', { class: 'muted', text: 'Switch to or open gemini.google.com to use inline canvas previews, skill injection, and snapshots.' }),
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn primary',
              text: 'Open Gemini',
              onClick: () => extApi.tabs.create({ url: 'https://gemini.google.com/app' })
            }),
            el('button', {
              class: 'btn',
              text: 'Refresh',
              onClick: async () => { await refreshLiveTabStatus(); renderLive(); }
            })
          ])
        ])
      );
    } else {
      const armedCount = state.skills.filter((s) => s.isArmedForAutoAttach).length;
      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'card-row' }, [
            el('h2', { text: 'Live Container Controls' }),
            el('span', { class: 'badge html', text: `${state.liveStatus ? state.liveStatus.canvasCount : 0} canvases` })
          ]),
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn ' + (state.prefs.previewOnly ? 'active' : ''),
              text: state.prefs.previewOnly ? 'Preview Only ✓' : 'Code & Preview',
              onClick: () => savePrefs({ previewOnly: !state.prefs.previewOnly })
            }),
            el('button', {
              class: 'btn ' + (state.prefs.autoAttachEnabled ? 'active' : ''),
              text: state.prefs.autoAttachEnabled ? `Auto Skills (${armedCount})` : 'Auto Skills Off',
              onClick: () => savePrefs({ autoAttachEnabled: !state.prefs.autoAttachEnabled })
            }),
            el('button', {
              class: 'btn',
              text: 'Scan Now',
              onClick: async () => {
                const resp = await sendToTab(state.liveTab.id, { type: 'IUFG_SCAN_NOW' });
                showToast(resp ? `Scanned (${resp.canvasCount} live)` : 'Reload Gemini tab once to attach');
                await refreshLiveTabStatus();
                renderLive();
              }
            }),
            el('button', {
              class: 'btn primary',
              text: 'Snapshot',
              onClick: async () => {
                const resp = await sendToTab(state.liveTab.id, { type: 'IUFG_TAKE_SNAPSHOT' });
                if (resp && resp.ok) {
                  const fresh = await IUFG.loadAllState();
                  state.snapshots = fresh.snapshots;
                  showToast('Saved offline snapshot');
                  renderOffline();
                } else {
                  showToast('Reload Gemini tab once to capture');
                }
              }
            })
          ])
        ])
      );

      root.appendChild(
        el('div', { class: 'card' }, [
          el('h2', { text: 'Quick Skill Chips' }),
          el('div', { class: 'muted', text: 'Click a chip to insert its prompt straight into Gemini\'s composer.' }),
          el('div', { class: 'chip-grid' },
            state.skills.map((s) =>
              el('button', {
                class: 'btn ' + (s.isArmedForAutoAttach && state.prefs.autoAttachEnabled ? 'active' : ''),
                text: s.shortChipLabel,
                title: s.instructionPrompt,
                onClick: async () => {
                  const resp = await sendToTab(state.liveTab.id, {
                    type: 'IUFG_INJECT_SKILL',
                    label: s.shortChipLabel,
                    prompt: s.instructionPrompt
                  });
                  showToast(resp && resp.ok ? `Injected "${s.shortChipLabel}"` : 'Composer not found');
                }
              })
            )
          )
        ])
      );
    }

    if (state.liveStatus && Array.isArray(state.liveStatus.canvases) && state.liveStatus.canvases.length > 0) {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('h2', { text: 'Detected on This Page' }),
          ...state.liveStatus.canvases.map((c) =>
            el('div', { class: 'card-row' }, [
              el('div', { style: 'display:flex;align-items:center;gap:6px;min-width:0;flex:1;' }, [
                el('span', { class: 'badge ' + c.type.toLowerCase(), text: c.type }),
                el('span', { class: 'title-ellipsis', text: c.title })
              ]),
              el('button', {
                class: 'btn',
                text: 'Open ⤢',
                onClick: () => openCanvasInViewer(c)
              })
            ])
          )
        ])
      );
    }
  }

  function renderCanvases() {
    const root = document.getElementById('tab-canvases');
    root.textContent = '';

    const pasteArea = el('textarea', { placeholder: 'Paste ```html / ```svg markdown or raw HTML/SVG code…' });
    root.appendChild(
      el('div', { class: 'card' }, [
        el('h2', { text: 'Paste & Import Canvas' }),
        pasteArea,
        el('div', { class: 'btn-group' }, [
          el('button', {
            class: 'btn primary',
            text: 'Import Canvas',
            onClick: async () => {
              const found = IUFG.extractCanvasesFromText(pasteArea.value);
              if (found.length === 0) {
                showToast('No HTML or SVG code found');
                return;
              }
              const byKey = new Map(state.canvases.map((c) => [c.key, c]));
              found.forEach((f) => byKey.set(f.key, f));
              const merged = Array.from(byKey.values()).sort((a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || (b.createdAt || 0) - (a.createdAt || 0));
              pasteArea.value = '';
              await saveCanvases(merged);
              showToast(`Imported ${found.length} canvas(es)`);
            }
          })
        ])
      ])
    );

    if (state.canvases.length === 0) {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'muted', text: 'No canvases saved yet. Ask Gemini for an HTML or SVG canvas, or paste one above.' })
        ])
      );
      return;
    }

    state.canvases.forEach((c) => {
      const miniSandbox = IUFG.createSandboxFrame({
        className: 'canvas-mini-frame',
        loading: 'lazy'
      });
      miniSandbox.render(c.type, c.code, {
        backdrop: state.prefs.defaultBackdrop,
        viewport: 'desktop'
      });
      const iframe = miniSandbox.iframe;

      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'card-row' }, [
            el('div', { style: 'display:flex;align-items:center;gap:6px;min-width:0;flex:1;' }, [
              el('span', { class: 'badge ' + c.type.toLowerCase(), text: c.type }),
              el('span', { class: 'title-ellipsis', text: c.title, title: c.title })
            ]),
            el('span', { class: 'muted', text: c.pinned ? 'Pinned' : '' })
          ]),
          iframe,
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn primary',
              text: 'Open ⤢',
              onClick: () => openCanvasInViewer(c)
            }),
            el('button', {
              class: 'btn ' + (c.pinned ? 'active' : ''),
              text: c.pinned ? 'Unpin' : 'Pin',
              onClick: async () => {
                const next = state.canvases
                  .map((x) => (x.key === c.key ? Object.assign({}, x, { pinned: !x.pinned }) : x))
                  .sort((a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || (b.createdAt || 0) - (a.createdAt || 0));
                await saveCanvases(next);
              }
            }),
            el('button', {
              class: 'btn',
              text: 'Download',
              onClick: () => {
                const mime = c.type === 'SVG' ? 'image/svg+xml;charset=utf-8' : 'text/html;charset=utf-8';
                IUFG.downloadTextFile(IUFG.slugifyFileName(c.title, c.type), c.code, mime);
              }
            }),
            el('button', {
              class: 'btn',
              text: 'Copy',
              onClick: async () => {
                try {
                  await navigator.clipboard.writeText(c.code);
                  showToast('Copied code');
                } catch (e) {
                  showToast('Copy blocked');
                }
              }
            }),
            el('button', {
              class: 'btn danger',
              text: 'Delete',
              onClick: async () => {
                await saveCanvases(state.canvases.filter((x) => x.key !== c.key));
                showToast('Deleted canvas');
              }
            })
          ])
        ])
      );
    });
  }

  function renderSkills() {
    const root = document.getElementById('tab-skills');
    root.textContent = '';

    root.appendChild(
      el('div', { class: 'card' }, [
        el('div', { class: 'card-row' }, [
          el('div', {}, [
            el('h2', { text: 'Auto-Attach Armed Skills' }),
            el('div', { class: 'muted', text: 'Prepend armed skill instructions automatically when sending in Gemini.' })
          ]),
          el('label', { class: 'switch' }, [
            el('input', {
              type: 'checkbox',
              checked: state.prefs.autoAttachEnabled,
              onChange: (ev) => savePrefs({ autoAttachEnabled: ev.target.checked })
            })
          ])
        ])
      ])
    );

    const nameInput = el('input', { type: 'text', placeholder: 'Skill name (e.g. Retro Pixel Game)' });
    const chipInput = el('input', { type: 'text', placeholder: 'Short chip label (e.g. Pixel)' });
    const promptInput = el('textarea', { placeholder: 'Prompt instructions to inject…' });
    root.appendChild(
      el('div', { class: 'card' }, [
        el('h2', { text: 'Add Custom Skill' }),
        nameInput,
        chipInput,
        promptInput,
        el('div', { class: 'btn-group' }, [
          el('button', {
            class: 'btn primary',
            text: 'Save Skill',
            onClick: async () => {
              const name = nameInput.value.trim();
              const prompt = promptInput.value.trim();
              if (!name || !prompt) {
                showToast('Enter a name and prompt');
                return;
              }
              const next = state.skills.concat([{
                id: 'custom_' + Date.now(),
                name,
                shortChipLabel: chipInput.value.trim().slice(0, 14) || name.slice(0, 12),
                category: 'Custom',
                instructionPrompt: prompt,
                isArmedForAutoAttach: false,
                isBuiltIn: false,
                sortOrder: state.skills.length + 1
              }]);
              nameInput.value = '';
              chipInput.value = '';
              promptInput.value = '';
              await saveSkills(next);
              showToast('Added custom skill');
            }
          })
        ])
      ])
    );

    state.skills.forEach((s) => {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'card-row' }, [
            el('div', { style: 'min-width:0;flex:1;' }, [
              el('div', { class: 'title-ellipsis', text: s.name }),
              el('div', { class: 'muted', text: `${s.category} · chip "${s.shortChipLabel}"` })
            ]),
            el('label', { class: 'switch', title: 'Arm for auto-attach' }, [
              el('span', { class: 'muted', text: 'Arm' }),
              el('input', {
                type: 'checkbox',
                checked: s.isArmedForAutoAttach,
                onChange: async (ev) => {
                  const next = state.skills.map((x) =>
                    x.id === s.id ? Object.assign({}, x, { isArmedForAutoAttach: ev.target.checked }) : x
                  );
                  await saveSkills(next);
                }
              })
            ])
          ]),
          el('div', { class: 'muted', text: s.instructionPrompt }),
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn primary',
              text: 'Inject Now',
              onClick: async () => {
                await refreshLiveTabStatus();
                if (!state.liveTab || !state.liveTab.url || !state.liveTab.url.startsWith('https://gemini.google.com')) {
                  showToast('Open gemini.google.com first');
                  return;
                }
                const resp = await sendToTab(state.liveTab.id, {
                  type: 'IUFG_INJECT_SKILL',
                  label: s.shortChipLabel,
                  prompt: s.instructionPrompt
                });
                showToast(resp && resp.ok ? `Injected "${s.shortChipLabel}"` : 'Reload Gemini tab first');
              }
            }),
            !s.isBuiltIn
              ? el('button', {
                  class: 'btn danger',
                  text: 'Delete',
                  onClick: async () => {
                    await saveSkills(state.skills.filter((x) => x.id !== s.id));
                    showToast('Deleted skill');
                  }
                })
              : null
          ])
        ])
      );
    });
  }

  function renderOffline() {
    const root = document.getElementById('tab-offline');
    root.textContent = '';

    if (state.selectedSnapshotId) {
      const snap = state.snapshots.find((x) => x.id === state.selectedSnapshotId);
      if (snap) {
        root.appendChild(
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn',
              text: '← Back',
              onClick: () => { state.selectedSnapshotId = null; renderOffline(); }
            }),
            el('button', {
              class: 'btn',
              text: 'Export JSON',
              onClick: () => IUFG.downloadTextFile((snap.title || 'snapshot').replace(/[^a-z0-9]+/gi, '_') + '.json', JSON.stringify(snap, null, 2), 'application/json')
            })
          ])
        );
        root.appendChild(
          el('div', { class: 'card' }, [
            el('h2', { text: snap.title }),
            el('div', { class: 'muted', text: `${new Date(snap.createdAt).toLocaleString()} · ${(snap.messages || []).length} messages · ${(snap.canvases || []).length} canvases` })
          ])
        );
        (snap.canvases || []).forEach((c) => {
          root.appendChild(
            el('div', { class: 'card' }, [
              el('div', { class: 'card-row' }, [
                el('div', { style: 'display:flex;align-items:center;gap:6px;min-width:0;flex:1;' }, [
                  el('span', { class: 'badge ' + c.type.toLowerCase(), text: c.type }),
                  el('span', { class: 'title-ellipsis', text: c.title })
                ]),
                el('button', { class: 'btn primary', text: 'Open ⤢', onClick: () => openCanvasInViewer(c) })
              ])
            ])
          );
        });
        (snap.messages || []).slice(0, 40).forEach((m) => {
          root.appendChild(
            el('div', { class: 'msg-box' }, [
              el('div', { class: 'msg-role ' + (m.role === 'USER' ? 'user' : ''), text: m.role }),
              document.createTextNode(m.text)
            ])
          );
        });
        return;
      }
    }

    if (state.snapshots.length === 0) {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'muted', text: 'No offline snapshots yet. Click Snapshot on a Gemini conversation to archive messages and canvases locally.' })
        ])
      );
      return;
    }

    state.snapshots.forEach((snap) => {
      root.appendChild(
        el('div', { class: 'card' }, [
          el('div', { class: 'title-ellipsis', text: snap.title }),
          el('div', { class: 'muted', text: `${new Date(snap.createdAt).toLocaleString()} · ${(snap.messages || []).length} msgs · ${(snap.canvases || []).length} canvases` }),
          el('div', { class: 'btn-group' }, [
            el('button', {
              class: 'btn primary',
              text: 'View',
              onClick: () => { state.selectedSnapshotId = snap.id; renderOffline(); }
            }),
            el('button', {
              class: 'btn',
              text: 'Export JSON',
              onClick: () => IUFG.downloadTextFile((snap.title || 'snapshot').replace(/[^a-z0-9]+/gi, '_') + '.json', JSON.stringify(snap, null, 2), 'application/json')
            }),
            el('button', {
              class: 'btn danger',
              text: 'Delete',
              onClick: async () => {
                await saveSnapshots(state.snapshots.filter((x) => x.id !== snap.id));
                showToast('Deleted snapshot');
              }
            })
          ])
        ])
      );
    });
  }

  function renderSettings() {
    const root = document.getElementById('tab-settings');
    root.textContent = '';

    const toggleRow = (title, subtitle, checked, onChange) =>
      el('div', { class: 'card-row' }, [
        el('div', { style: 'min-width:0;flex:1;' }, [
          el('div', { style: 'font-weight:600;', text: title }),
          el('div', { class: 'muted', text: subtitle })
        ]),
        el('label', { class: 'switch' }, [
          el('input', { type: 'checkbox', checked, onChange: (ev) => onChange(ev.target.checked) })
        ])
      ]);

    const bgSelect = el('select', {
      onChange: (ev) => savePrefs({ defaultBackdrop: ev.target.value })
    }, [
      el('option', { value: 'obsidian', text: 'Obsidian (#0A0D14)' }),
      el('option', { value: 'light', text: 'Light (#F8FAFC)' }),
      el('option', { value: 'checkerboard', text: 'Checkerboard (Transparency)' })
    ]);
    bgSelect.value = state.prefs.defaultBackdrop;

    const vpSelect = el('select', {
      onChange: (ev) => savePrefs({ defaultViewport: ev.target.value })
    }, [
      el('option', { value: 'desktop', text: 'Desktop (Full Width)' }),
      el('option', { value: 'mobile', text: 'Mobile (390px Frame)' })
    ]);
    vpSelect.value = state.prefs.defaultViewport;

    root.appendChild(
      el('div', { class: 'card' }, [
        el('h2', { text: 'Display & Behavior' }),
        toggleRow('Preview Only Mode', 'Hide raw HTML/SVG code blocks behind live inline cards', state.prefs.previewOnly, (v) => savePrefs({ previewOnly: v })),
        toggleRow('Auto-Attach Armed Skills', 'Prepend armed skills when clicking Send or pressing Enter', state.prefs.autoAttachEnabled, (v) => savePrefs({ autoAttachEnabled: v })),
        toggleRow('Show Floating Dock', 'Display bottom-right Studio pill on gemini.google.com', state.prefs.showFloatingDock, (v) => savePrefs({ showFloatingDock: v })),
        toggleRow('Mirror Gemini Web Accent', 'Adapt extension accent color to Gemini\'s detected theme', state.prefs.mirrorWebAccent, (v) => savePrefs({ mirrorWebAccent: v }))
      ])
    );

    root.appendChild(
      el('div', { class: 'card' }, [
        el('h2', { text: 'Default Preview Backdrop' }),
        bgSelect,
        el('h2', { text: 'Default Modal Viewport', style: 'margin-top:6px;' }),
        vpSelect
      ])
    );

    root.appendChild(
      el('div', { class: 'card' }, [
        el('h2', { text: 'Web UI Sync Profile' }),
        state.webProfile
          ? el('div', {
              class: 'muted',
              text: `Hash: ${state.webProfile.versionHash} · Theme: ${state.webProfile.detectedTheme} · Accent: ${state.webProfile.detectedAccentHex} · Composer: ${state.webProfile.composerSelector}`
            })
          : el('div', { class: 'muted', text: 'Open gemini.google.com to fingerprint its active UI.' })
      ])
    );
  }

  function renderAll() {
    updateHeader();
    renderLive();
    renderCanvases();
    renderSkills();
    renderOffline();
    renderSettings();
  }

  function wireChromeButtons() {
    document.querySelectorAll('.tab').forEach((btn) => {
      btn.addEventListener('click', () => {
        const target = btn.getAttribute('data-tab');
        document.querySelectorAll('.tab').forEach((b) => b.classList.toggle('active', b === btn));
        document.querySelectorAll('.panel').forEach((p) => p.classList.toggle('active', p.id === 'tab-' + target));
      });
    });

    const sideBtn = document.getElementById('openSidePanelBtn');
    if (extApi.sidePanel && extApi.sidePanel.open) {
      sideBtn.addEventListener('click', async () => {
        const tab = await getActiveTab();
        if (tab && tab.windowId != null) {
          extApi.sidePanel.open({ windowId: tab.windowId }).then(() => window.close()).catch(() => {});
        }
      });
    } else if (extApi.sidebarAction && extApi.sidebarAction.open) {
      sideBtn.addEventListener('click', () => {
        extApi.sidebarAction.open().catch(() => {});
      });
    } else {
      sideBtn.classList.add('hidden');
    }

    document.getElementById('openFullTabBtn').addEventListener('click', () => {
      extApi.tabs.create({ url: extApi.runtime.getURL('studio.html') });
    });
  }

  async function init() {
    wireChromeButtons();
    const loaded = await IUFG.loadAllState();
    state.prefs = loaded.prefs;
    state.skills = loaded.skills;
    state.canvases = loaded.canvases;
    state.snapshots = loaded.snapshots;
    state.webProfile = loaded.webProfile;
    await refreshLiveTabStatus();
    renderAll();
  }

  init();
})();
