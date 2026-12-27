package com.example.webview

import com.example.data.local.CanvasBackdrop

object SandboxedCanvasHtml {

    fun buildDocument(
        artifactType: String,
        sourceCode: String,
        backdrop: CanvasBackdrop,
        mobileViewport: Boolean = true,
        inlineAutoHeightId: String? = null
    ): String {
        val bgCss = when (backdrop) {
            CanvasBackdrop.OBSIDIAN -> "background:#0A0D14;color:#EEF2FA;"
            CanvasBackdrop.LIGHT -> "background:#F8FAFC;color:#0F172A;"
            CanvasBackdrop.CHECKERBOARD -> """
                background-color:#131926;
                background-image:
                  linear-gradient(45deg,#1C2538 25%,transparent 25%),
                  linear-gradient(-45deg,#1C2538 25%,transparent 25%),
                  linear-gradient(45deg,transparent 75%,#1C2538 75%),
                  linear-gradient(-45deg,transparent 75%,#1C2538 75%);
                background-size:20px 20px;
                background-position:0 0,0 10px,10px -10px,-10px 0;
                color:#EEF2FA;
            """.trimIndent()
        }
        val viewportMeta = if (mobileViewport) {
            """<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=3.0">"""
        } else {
            """<meta name="viewport" content="width=1024,initial-scale=0.5,maximum-scale=3.0">"""
        }

        // Optional height reporter so inline response cards fit their diagram/app snugly
        val autoHeightScript = if (inlineAutoHeightId != null) {
            val safeId = inlineAutoHeightId.replace("'", "")
            """
            <script>
            (function(){
              var id = '$safeId';
              var lastH = 0;
              function sendH(){
                try {
                  var b = document.body;
                  var d = document.documentElement;
                  var h = Math.max(
                    b ? b.scrollHeight : 0,
                    b ? b.offsetHeight : 0,
                    d ? d.scrollHeight : 0
                  );
                  if (h > 40 && Math.abs(h - lastH) > 4) {
                    lastH = h;
                    parent.postMessage({ type: 'prism_resize', id: id, height: h }, '*');
                  }
                } catch(e){}
              }
              window.addEventListener('load', function(){ sendH(); setTimeout(sendH, 250); setTimeout(sendH, 800); });
              if (window.ResizeObserver) {
                try { new ResizeObserver(sendH).observe(document.documentElement); } catch(e){}
              }
              setTimeout(sendH, 80);
            })();
            </script>
            """.trimIndent()
        } else ""

        val inlineOverrideCss = if (inlineAutoHeightId != null) {
            """
            <style>
              html, body {
                min-height: 0 !important;
                height: auto !important;
                overflow-x: hidden;
              }
            </style>
            """.trimIndent()
        } else ""

        val trimmed = sourceCode.trim()
        return if (artifactType.equals("SVG", ignoreCase = true) ||
            (trimmed.startsWith("<svg", ignoreCase = true) && !trimmed.contains("<html", ignoreCase = true))
        ) {
            """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              $viewportMeta
              <style>
                html, body {
                  margin: 0;
                  padding: 14px;
                  box-sizing: border-box;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  $bgCss
                  overflow: auto;
                }
                svg {
                  max-width: 100%;
                  width: auto;
                  height: auto;
                  display: block;
                }
              </style>
              $inlineOverrideCss
            </head>
            <body>
              $trimmed
              $autoHeightScript
            </body>
            </html>
            """.trimIndent()
        } else {
            val lower = trimmed.lowercase()
            if (lower.contains("<!doctype html") || lower.contains("<html")) {
                var doc = trimmed
                if (!lower.contains("name=\"viewport\"") && lower.contains("<head")) {
                    doc = doc.replaceFirst(
                        Regex("<head[^>]*>", RegexOption.IGNORE_CASE),
                        "$0\n$viewportMeta"
                    )
                }
                if (inlineOverrideCss.isNotEmpty() && doc.contains("</head>", ignoreCase = true)) {
                    doc = doc.replaceFirst(
                        Regex("</head>", RegexOption.IGNORE_CASE),
                        "$inlineOverrideCss\n</head>"
                    )
                }
                if (autoHeightScript.isNotEmpty()) {
                    doc = if (doc.contains("</body>", ignoreCase = true)) {
                        doc.replaceFirst(
                            Regex("</body>", RegexOption.IGNORE_CASE),
                            "$autoHeightScript\n</body>"
                        )
                    } else {
                        "$doc\n$autoHeightScript"
                    }
                }
                doc
            } else {
                """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  $viewportMeta
                  <style>
                    html, body {
                      margin: 0;
                      padding: 14px;
                      box-sizing: border-box;
                      font-family: system-ui, -apple-system, sans-serif;
                      $bgCss
                    }
                  </style>
                  $inlineOverrideCss
                </head>
                <body>
                  $trimmed
                  $autoHeightScript
                </body>
                </html>
                """.trimIndent()
            }
        }
    }
}
