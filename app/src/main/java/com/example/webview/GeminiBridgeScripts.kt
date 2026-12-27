package com.example.webview

import com.example.data.local.UserAgentProfile
import org.json.JSONObject

object GeminiBridgeScripts {

    const val GEMINI_HOME_URL = "https://gemini.google.com/app"

    fun userAgentFor(profile: UserAgentProfile, defaultUa: String): String = when (profile) {
        UserAgentProfile.MOBILE_CHROME ->
            defaultUa
                .replace("; wv)", ")")
                .replace("; wv ", " ")
                .replace(Regex("Version/\\d+\\.\\d+\\s+"), "")
                .trim()
        UserAgentProfile.DESKTOP_CHROME -> {
            val chromeVer = Regex("Chrome/(\\d+\\.\\d+\\.\\d+\\.\\d+)")
                .find(defaultUa)?.groupValues?.get(1) ?: "134.0.0.0"
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Safari/537.36"
        }
        UserAgentProfile.DEFAULT_WEBVIEW -> defaultUa
    }

    fun buildBootstrapScript(previewOnly: Boolean): String {
        val initialClass = if (previewOnly) "true" else "false"
        return """
        (function() {
          if (window.__prismInstalled) {
            if (window.__prismSetPreviewOnly) window.__prismSetPreviewOnly($initialClass);
            if (window.__prismFitViewport) window.__prismFitViewport();
            if (window.__prismScan) window.__prismScan();
            return;
          }
          window.__prismInstalled = true;
          window.__prismPreviewOnly = $initialClass;
          window.__prismAutoAttachEnabled = false;
          window.__prismAutoAttachPrompt = '';
          window.__prismCardIndex = 0;
          window.__prismArtifacts = {};
          window.__prismSeenKeys = new Set();

          var styleEl = document.getElementById('prism-canvas-style');
          if (!styleEl) {
            styleEl = document.createElement('style');
            styleEl.id = 'prism-canvas-style';
            styleEl.textContent = [
              'html.prism-preview-only [data-prism-has-card="true"]:not([data-prism-peek="true"]) {',
              '  display: none !important;',
              '  visibility: hidden !important;',
              '  height: 0 !important;',
              '  max-height: 0 !important;',
              '  overflow: hidden !important;',
              '  margin: 0 !important;',
              '  padding: 0 !important;',
              '}',
              '.prism-inline-card {',
              '  margin: 10px 0 14px 0;',
              '  border-radius: 16px;',
              '  overflow: hidden;',
              '  background: #0A0D14;',
              '  border: 1px solid rgba(79,209,255,0.18);',
              '  box-shadow: 0 10px 26px rgba(0,0,0,0.42);',
              '  font-family: system-ui, -apple-system, sans-serif;',
              '  color: #EEF2FA;',
              '}',
              '.prism-card-head {',
              '  display: flex;',
              '  align-items: center;',
              '  justify-content: space-between;',
              '  gap: 8px;',
              '  padding: 7px 10px;',
              '  background: rgba(18,24,36,0.96);',
              '  border-bottom: 1px solid rgba(38,49,71,0.75);',
              '}',
              '.prism-card-title-wrap {',
              '  display: flex;',
              '  align-items: center;',
              '  gap: 7px;',
              '  min-width: 0;',
              '}',
              '.prism-badge {',
              '  font-size: 9px;',
              '  font-weight: 700;',
              '  letter-spacing: 0.08em;',
              '  padding: 2px 6px;',
              '  border-radius: 999px;',
              '  flex-shrink: 0;',
              '}',
              '.prism-badge-html { background: rgba(79,209,255,0.14); color: #4FD1FF; border: 1px solid rgba(79,209,255,0.32); }',
              '.prism-badge-svg { background: rgba(139,124,255,0.16); color: #B4AAFF; border: 1px solid rgba(139,124,255,0.36); }',
              '.prism-card-title {',
              '  font-size: 12px;',
              '  font-weight: 600;',
              '  color: #E2E8F5;',
              '  white-space: nowrap;',
              '  overflow: hidden;',
              '  text-overflow: ellipsis;',
              '}',
              '.prism-card-actions { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }',
              '.prism-btn {',
              '  appearance: none;',
              '  border: 1px solid #2A354C;',
              '  background: #171E2E;',
              '  color: #C9D6EE;',
              '  font-size: 11px;',
              '  font-weight: 600;',
              '  padding: 5px 9px;',
              '  border-radius: 9px;',
              '  cursor: pointer;',
              '  line-height: 1;',
              '}',
              '.prism-btn-icon {',
              '  min-width: 30px;',
              '  height: 26px;',
              '  padding: 0 7px;',
              '  display: inline-flex;',
              '  align-items: center;',
              '  justify-content: center;',
              '  font-size: 13px;',
              '}',
              '.prism-preview-frame {',
              '  width: 100%;',
              '  height: 240px;',
              '  min-height: 120px;',
              '  max-height: 460px;',
              '  border: 0;',
              '  display: block;',
              '  background: #0A0D14;',
              '}',
              'input-area-v2, .input-area-container {',
              '  opacity: 1 !important;',
              '  visibility: visible !important;',
              '}',
              '.prism-pinned-composer {',
              '  position: fixed !important;',
              '  left: 0 !important;',
              '  right: 0 !important;',
              '  bottom: 0 !important;',
              '  z-index: 9998 !important;',
              '  background: inherit !important;',
              '}'
            ].join('\n');
            (document.head || document.documentElement).appendChild(styleEl);
          }

          window.__prismLastVh = 0;
          window.__prismFitViewport = function(forceResize) {
            try {
              var vh = window.innerHeight || document.documentElement.clientHeight || 0;
              if (vh < 120) return;
              // Ensure Angular outer app shell respects embedded WebView height
              var shellSelectors = ['chat-app', 'bard-sidenav-container', 'bard-sidenav-content'];
              for (var s = 0; s < shellSelectors.length; s++) {
                var shell = document.querySelector(shellSelectors[s]);
                if (shell && shell.getBoundingClientRect().height > vh + 8) {
                  shell.style.height = vh + 'px';
                  shell.style.maxHeight = vh + 'px';
                }
              }
              // Pin Gemini's composer only if it drifted below the visible WebView edge
              var composerBox = document.querySelector('input-area-v2, .input-area-container, [data-test-id="input-area"]') ||
                (findComposer && findComposer().el ? findComposer().el.closest('input-area-v2, .input-area-container, form') : null);
              if (composerBox) {
                var rect = composerBox.getBoundingClientRect();
                if (rect.height > 0 && rect.bottom > vh + 6) {
                  composerBox.classList.add('prism-pinned-composer');
                }
              }
              if (forceResize || Math.abs(window.__prismLastVh - vh) > 4) {
                window.__prismLastVh = vh;
                window.dispatchEvent(new Event('resize'));
              }
            } catch (e) {}
          };

          window.__prismSetPreviewOnly = function(enabled) {
            window.__prismPreviewOnly = !!enabled;
            if (window.__prismPreviewOnly) {
              document.documentElement.classList.add('prism-preview-only');
            } else {
              document.documentElement.classList.remove('prism-preview-only');
            }
          };
          window.__prismSetPreviewOnly($initialClass);

          function hashText(str) {
            var h = 2166136261;
            for (var i = 0; i < str.length; i++) {
              h ^= str.charCodeAt(i);
              h += (h << 1) + (h << 4) + (h << 7) + (h << 8) + (h << 24);
            }
            return (h >>> 0).toString(16);
          }

          function detectCanvasType(codeEl, rawText) {
            var cls = ((codeEl && codeEl.className) || '') + ' ' + ((codeEl && codeEl.parentElement && codeEl.parentElement.className) || '');
            var lowerCls = cls.toLowerCase();
            var trimmed = (rawText || '').trim();
            var lower = trimmed.toLowerCase();
            if (lowerCls.indexOf('svg') !== -1 || (lower.indexOf('<svg') !== -1 && lower.indexOf('</svg>') !== -1 && lower.indexOf('<html') === -1)) {
              return 'SVG';
            }
            if (lowerCls.indexOf('html') !== -1 || lower.indexOf('<!doctype html') !== -1 || lower.indexOf('<html') !== -1 ||
                (lower.indexOf('<style') !== -1 && lower.indexOf('<') !== -1) ||
                (lower.indexOf('<canvas') !== -1 && lower.indexOf('<script') !== -1)) {
              return 'HTML';
            }
            var blockWrapper = codeEl ? codeEl.closest('code-block, .code-block') : null;
            if (blockWrapper) {
              var headerEl = blockWrapper.querySelector('.code-block-decoration, [class*="header"], span');
              var headerText = headerEl ? (headerEl.textContent || '').trim().toLowerCase() : '';
              if (headerText === 'svg') return 'SVG';
              if (headerText === 'html' || headerText === 'htm') return 'HTML';
            }
            return null;
          }

          function inferTitle(code, type, index) {
            var headerMatch = code.match(/<!--\s*canvas\s*:\s*([^|\-]+?)(?:\s*\|\s*(?:html|svg))?\s*-->/i);
            if (headerMatch && headerMatch[1]) return headerMatch[1].trim().slice(0, 48);
            var titleMatch = code.match(/<title[^>]*>([^<]+)<\/title>/i);
            if (titleMatch && titleMatch[1]) return titleMatch[1].trim().slice(0, 48);
            return type === 'SVG' ? ('SVG Canvas #' + index) : ('Interactive Canvas #' + index);
          }

          function wrapForIframe(type, code) {
            if (type === 'SVG') {
              return '<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">' +
                '<style>html,body{margin:0;height:100%;display:flex;align-items:center;justify-content:center;background:#0A0D14;overflow:hidden;padding:8px;box-sizing:border-box;}svg{max-width:100%;max-height:100%;width:auto;height:auto;}</style>' +
                '</head><body>' + code + '</body></html>';
            }
            return code;
          }

          function findCodeBlocks() {
            var selectors = [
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
            var seenContainers = new Set();
            var collected = [];
            var matchedSelector = 'none';
            for (var i = 0; i < selectors.length; i++) {
              var nodes = document.querySelectorAll(selectors[i]);
              if (nodes && nodes.length > 0) {
                if (matchedSelector === 'none') matchedSelector = selectors[i];
                for (var j = 0; j < nodes.length; j++) {
                  var n = nodes[j];
                  var box = n.closest('code-block, .code-block, pre') || n;
                  if (seenContainers.has(box)) continue;
                  seenContainers.add(box);
                  collected.push(n);
                }
              }
            }
            return { nodes: collected, selector: matchedSelector };
          }

          function findComposer() {
            var selectors = [
              'rich-textarea [contenteditable="true"]',
              'div.ql-editor[contenteditable="true"]',
              'div[contenteditable="true"][role="textbox"]',
              'textarea[aria-label]',
              'textarea'
            ];
            for (var i = 0; i < selectors.length; i++) {
              var el = document.querySelector(selectors[i]);
              if (el) return { el: el, selector: selectors[i] };
            }
            return { el: null, selector: 'none' };
          }

          if (!window.__prismResizeHooked) {
            window.__prismResizeHooked = true;
            window.addEventListener('message', function(ev) {
              var d = ev && ev.data;
              if (!d || d.type !== 'prism_resize' || !d.id) return;
              var frame = document.querySelector('iframe[data-prism-frame-id="' + d.id + '"]');
              if (!frame) return;
              var clamped = Math.max(120, Math.min(460, Math.round(Number(d.height) || 240) + 12));
              frame.style.height = clamped + 'px';
            });
          }

          function findOutermostCodeWrapper(codeEl) {
            // Walk up past pre + header bar so Preview Only hides the entire HTML copy/download frame
            var best = codeEl.closest('code-block') || codeEl.closest('.code-block') || codeEl.closest('.formatted-code-block-internal-container');
            if (best && best.parentNode) return best;
            return codeEl.closest('pre') || codeEl.parentElement;
          }

          function buildInlineCard(id, title, type, code, codeContainer) {
            var card = document.createElement('div');
            card.className = 'prism-inline-card';
            card.setAttribute('data-prism-card-id', id);

            var head = document.createElement('div');
            head.className = 'prism-card-head';

            var titleWrap = document.createElement('div');
            titleWrap.className = 'prism-card-title-wrap';

            var badge = document.createElement('span');
            badge.className = 'prism-badge ' + (type === 'SVG' ? 'prism-badge-svg' : 'prism-badge-html');
            badge.textContent = type;

            var titleEl = document.createElement('span');
            titleEl.className = 'prism-card-title';
            titleEl.textContent = title;

            titleWrap.appendChild(badge);
            titleWrap.appendChild(titleEl);

            var actions = document.createElement('div');
            actions.className = 'prism-card-actions';

            var peekBtn = document.createElement('button');
            peekBtn.type = 'button';
            peekBtn.className = 'prism-btn';
            peekBtn.textContent = 'Code';
            peekBtn.setAttribute('aria-label', 'Toggle code');
            peekBtn.addEventListener('click', function(ev) {
              ev.preventDefault();
              ev.stopPropagation();
              var isPeeking = codeContainer.getAttribute('data-prism-peek') === 'true';
              codeContainer.setAttribute('data-prism-peek', isPeeking ? 'false' : 'true');
              peekBtn.textContent = isPeeking ? 'Code' : 'Hide';
            });

            var fullscreenBtn = document.createElement('button');
            fullscreenBtn.type = 'button';
            fullscreenBtn.className = 'prism-btn prism-btn-icon';
            fullscreenBtn.textContent = '⤢';
            fullscreenBtn.setAttribute('aria-label', 'Open full screen');
            fullscreenBtn.addEventListener('click', function(ev) {
              ev.preventDefault();
              ev.stopPropagation();
              if (window.PrismBridge && window.PrismBridge.onOpenCanvas) {
                var item = window.__prismArtifacts[id];
                if (item) {
                  window.PrismBridge.onOpenCanvas(JSON.stringify(item));
                }
              }
            });

            actions.appendChild(peekBtn);
            actions.appendChild(fullscreenBtn);
            head.appendChild(titleWrap);
            head.appendChild(actions);
            card.appendChild(head);

            // Register HTML/SVG synchronously in Kotlin memory and load via same-origin virtual route.
            // sandbox="allow-scripts" (NO allow-same-origin) keeps an opaque null origin with zero access to Google cookies/DOM.
            var registered = false;
            try {
              if (window.PrismBridge && window.PrismBridge.registerInlineCanvas) {
                registered = !!window.PrismBridge.registerInlineCanvas(id, type, code);
              }
            } catch (e) {
              registered = false;
            }

            var iframe = document.createElement('iframe');
            iframe.className = 'prism-preview-frame';
            iframe.setAttribute('data-prism-frame-id', id);
            iframe.setAttribute('sandbox', 'allow-scripts');
            iframe.setAttribute('loading', 'eager');

            if (registered) {
              iframe.src = 'https://gemini.google.com/__prism_canvas__/' + encodeURIComponent(id) + '.html';
            } else {
              try {
                iframe.srcdoc = wrapForIframe(type, code);
              } catch (e) {}
            }
            card.appendChild(iframe);
            return card;
          }

          window.__prismLastLenMap = new WeakMap();
          window.__prismStableTimeMap = new WeakMap();

          function extractRawCode(codeEl) {
            // Prefer innerText to preserve real newlines (critical for // JS comments)
            var t = (codeEl.innerText || codeEl.textContent || '').replace(/\u00a0/g, ' ').trim();
            return t;
          }

          function isBlockReady(type, raw, container) {
            var lower = raw.toLowerCase();
            if (type === 'SVG' && lower.indexOf('</svg>') !== -1) return true;
            if (type === 'HTML' && (lower.indexOf('</html>') !== -1 || (lower.indexOf('</body>') !== -1 && raw.length > 60))) return true;
            // Fallback: wait until text stops growing for at least 1.5s
            var now = Date.now();
            var prevLen = window.__prismLastLenMap.get(container) || 0;
            if (raw.length !== prevLen) {
              window.__prismLastLenMap.set(container, raw.length);
              window.__prismStableTimeMap.set(container, now);
              return false;
            }
            var stableSince = window.__prismStableTimeMap.get(container) || now;
            return raw.length >= 60 && (now - stableSince) >= 1500;
          }

          window.__prismRetryTimer = null;

          window.__prismScan = function() {
            var blockResult = findCodeBlocks();
            var nodes = blockResult.nodes;
            var batch = [];
            var needsRetry = false;

            for (var i = 0; i < nodes.length; i++) {
              var codeEl = nodes[i];
              var raw = extractRawCode(codeEl);
              if (raw.length < 28) continue;
              var type = detectCanvasType(codeEl, raw);
              if (!type) continue;

              var container = findOutermostCodeWrapper(codeEl);
              if (!container || !container.parentNode) continue;

              // Wait until block is complete or streaming stabilized
              if (!isBlockReady(type, raw, container)) {
                needsRetry = true;
                continue;
              }

              var fp = type + '_' + hashText(raw.replace(/\s+/g, ' '));
              var nextSib = container.nextElementSibling;
              var hasSameCard = nextSib && nextSib.getAttribute && nextSib.getAttribute('data-prism-card-id') === fp;
              if (hasSameCard) continue;

              // Remove stale card on the same container if streaming updated its hash
              if (nextSib && nextSib.classList && nextSib.classList.contains('prism-inline-card')) {
                nextSib.parentNode.removeChild(nextSib);
              }

              window.__prismCardIndex += 1;
              var title = inferTitle(raw, type, window.__prismCardIndex);
              var payload = { title: title, type: type, code: raw, url: location.href, key: fp };
              window.__prismArtifacts[fp] = payload;

              container.setAttribute('data-prism-has-card', 'true');
              if (container.getAttribute('data-prism-peek') !== 'true') {
                container.setAttribute('data-prism-peek', 'false');
              }

              try {
                var card = buildInlineCard(fp, title, type, raw, container);
                container.parentNode.insertBefore(card, container.nextSibling);
              } catch (e) {}

              if (!window.__prismSeenKeys.has(fp)) {
                window.__prismSeenKeys.add(fp);
                batch.push(payload);
              }
            }

            if (needsRetry) {
              clearTimeout(window.__prismRetryTimer);
              window.__prismRetryTimer = setTimeout(window.__prismScan, 1600);
            }

            if (batch.length > 0 && window.PrismBridge && window.PrismBridge.onCanvasesDetected) {
              try {
                window.PrismBridge.onCanvasesDetected(JSON.stringify({ url: location.href, items: batch }));
              } catch (e) {}
            }
          };

          window.__prismInjectSkill = function(promptText) {
            var res = findComposer();
            var el = res.el;
            if (!el) return false;
            try {
              el.focus();
              if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                var current = (el.value || '').trim();
                var next = current.length > 0 ? (promptText + '\n\n' + current) : (promptText + '\n\n');
                el.value = next;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
              } else {
                var existingText = (el.innerText || el.textContent || '').trim();
                if (existingText.indexOf(promptText.slice(0, 32)) !== -1) return true;
                var toInsert = existingText.length > 0 ? (promptText + '\n\n') : (promptText + '\n\n');
                var inserted = document.execCommand && document.execCommand('insertText', false, toInsert);
                if (!inserted) {
                  el.textContent = toInsert + existingText;
                  el.dispatchEvent(new InputEvent('input', { bubbles: true, data: toInsert }));
                }
                return true;
              }
            } catch (e) {
              return false;
            }
          };

          window.__prismSetAutoAttach = function(enabled, promptText) {
            window.__prismAutoAttachEnabled = !!enabled;
            window.__prismAutoAttachPrompt = promptText || '';
          };

          if (!window.__prismSendHooked) {
            window.__prismSendHooked = true;
            document.addEventListener('click', function(ev) {
              if (!window.__prismAutoAttachEnabled || !window.__prismAutoAttachPrompt) return;
              var btn = ev.target && ev.target.closest ? ev.target.closest('button[aria-label*="Send" i], button.send-button, [data-test-id*="send" i]') : null;
              if (btn) {
                window.__prismInjectSkill(window.__prismAutoAttachPrompt);
              }
            }, true);
            document.addEventListener('keydown', function(ev) {
              if (!window.__prismAutoAttachEnabled || !window.__prismAutoAttachPrompt) return;
              if (ev.key === 'Enter' && !ev.shiftKey) {
                var res = findComposer();
                if (res.el && (ev.target === res.el || res.el.contains(ev.target))) {
                  window.__prismInjectSkill(window.__prismAutoAttachPrompt);
                }
              }
            }, true);
          }

          window.__prismReportWebUiProfile = function() {
            try {
              var bodyStyle = getComputedStyle(document.body || document.documentElement);
              var bgRaw = bodyStyle.backgroundColor || 'rgb(10,13,20)';
              var toHex = function(rgb) {
                var m = (rgb || '').match(/\d+/g);
                if (!m || m.length < 3) return '#0A0D14';
                return '#' + [m[0], m[1], m[2]].map(function(n) {
                  var h = parseInt(n, 10).toString(16);
                  return h.length === 1 ? '0' + h : h;
                }).join('').toUpperCase();
              };
              var lum = function(rgb) {
                var m = (rgb || '').match(/\d+/g);
                if (!m || m.length < 3) return 0.1;
                return (0.299 * parseInt(m[0],10) + 0.587 * parseInt(m[1],10) + 0.114 * parseInt(m[2],10)) / 255;
              };
              var accentEl = document.querySelector('a, button[aria-label*="Send" i], [class*="send"]');
              var accentRaw = accentEl ? getComputedStyle(accentEl).color : 'rgb(79,209,255)';
              var composerInfo = findComposer();
              var codeInfo = findCodeBlocks();
              var themePolarity = lum(bgRaw) > 0.5 ? 'light' : 'dark';
              var styleTags = document.querySelectorAll('style, link[rel="stylesheet"]').length;
              var signature = themePolarity + '|' + toHex(bgRaw) + '|' + toHex(accentRaw) + '|' + composerInfo.selector + '|' + codeInfo.selector + '|' + styleTags;
              var versionHash = hashText(signature);

              if (window.PrismBridge && window.PrismBridge.onWebUiProfile) {
                window.PrismBridge.onWebUiProfile(JSON.stringify({
                  versionHash: versionHash,
                  detectedTheme: themePolarity,
                  detectedBgHex: toHex(bgRaw),
                  detectedAccentHex: toHex(accentRaw),
                  composerSelector: composerInfo.selector,
                  codeBlockSelector: codeInfo.selector
                }));
              }
            } catch (e) {}
          };

          window.__prismExtractSnapshot = function() {
            var msgs = [];
            var msgNodes = document.querySelectorAll('user-query, model-response, [data-message-author-role], .conversation-container > div');
            for (var i = 0; i < msgNodes.length; i++) {
              var n = msgNodes[i];
              var tag = (n.tagName || '').toLowerCase();
              var roleAttr = (n.getAttribute && n.getAttribute('data-message-author-role')) || '';
              var role = (tag.indexOf('user') !== -1 || roleAttr === 'user') ? 'USER' : 'MODEL';
              var text = (n.innerText || '').trim();
              if (text.length > 0 && text.length < 20000) {
                msgs.push({ role: role, text: text });
              }
            }
            var canvases = [];
            Object.keys(window.__prismArtifacts || {}).forEach(function(k) {
              canvases.push(window.__prismArtifacts[k]);
            });
            var title = (document.title || 'Gemini Chat').replace(/\s*-\s*Google Gemini$/i, '').trim() || 'Gemini Chat';
            if (msgs.length > 0 && title === 'Gemini Chat') {
              title = msgs[0].text.slice(0, 48);
            }
            return JSON.stringify({
              title: title,
              url: location.href,
              messages: msgs.slice(0, 120),
              canvases: canvases
            });
          };

          var scanTimer = null;
          var observer = new MutationObserver(function() {
            clearTimeout(scanTimer);
            scanTimer = setTimeout(function() {
              window.__prismScan();
              if (window.__prismFitViewport) window.__prismFitViewport();
            }, 450);
          });
          observer.observe(document.documentElement || document.body, { childList: true, subtree: true });

          window.__prismScan();
          if (window.__prismFitViewport) {
            window.__prismFitViewport();
            setTimeout(window.__prismFitViewport, 500);
            setTimeout(window.__prismFitViewport, 1600);
          }
          setTimeout(window.__prismReportWebUiProfile, 1200);
        })();
        """.trimIndent()
    }

    fun setPreviewOnlyJs(previewOnly: Boolean): String =
        "if (window.__prismSetPreviewOnly) { window.__prismSetPreviewOnly(${if (previewOnly) "true" else "false"}); }"

    fun injectSkillJs(promptText: String): String {
        val escaped = JSONObject.quote(promptText)
        return "(function(){ return window.__prismInjectSkill ? window.__prismInjectSkill($escaped) : false; })();"
    }

    fun setAutoAttachJs(enabled: Boolean, combinedPrompt: String): String {
        val escaped = JSONObject.quote(combinedPrompt)
        return "if (window.__prismSetAutoAttach) { window.__prismSetAutoAttach(${if (enabled) "true" else "false"}, $escaped); }"
    }

    const val EXTRACT_SNAPSHOT_JS = "(function(){ return window.__prismExtractSnapshot ? window.__prismExtractSnapshot() : ''; })();"
    const val REPORT_PROFILE_JS = "if (window.__prismReportWebUiProfile) { window.__prismReportWebUiProfile(); }"
    const val SCAN_NOW_JS = "if (window.__prismScan) { window.__prismScan(); }"
}
