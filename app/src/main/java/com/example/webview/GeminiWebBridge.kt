package com.example.webview

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import com.example.data.local.CanvasBackdrop
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class DetectedCanvasPayload(
    val url: String,
    val title: String,
    val type: String,
    val code: String
)

data class WebUiProfilePayload(
    val versionHash: String,
    val detectedTheme: String,
    val detectedBgHex: String,
    val detectedAccentHex: String,
    val composerSelector: String,
    val codeBlockSelector: String
)

object InlineCanvasStore {
    const val VIRTUAL_PREFIX = "https://gemini.google.com/__prism_canvas__/"
    private val map = ConcurrentHashMap<String, Pair<String, String>>() // key -> (type, code)

    fun put(key: String, type: String, code: String) {
        val safeKey = key.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeKey.isNotEmpty() && code.isNotBlank()) {
            map[safeKey] = (if (type.equals("SVG", ignoreCase = true)) "SVG" else "HTML") to code
        }
    }

    fun getWrappedHtml(key: String): String? {
        val safeKey = key.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val entry = map[safeKey] ?: return null
        return SandboxedCanvasHtml.buildDocument(
            artifactType = entry.first,
            sourceCode = entry.second,
            backdrop = CanvasBackdrop.OBSIDIAN,
            mobileViewport = true,
            inlineAutoHeightId = safeKey
        )
    }
}

class GeminiWebBridge(
    private val trustedOriginProvider: () -> Boolean,
    private val onCanvasesDetected: (List<DetectedCanvasPayload>) -> Unit,
    private val onOpenCanvas: (DetectedCanvasPayload) -> Unit,
    private val onWebUiProfile: (WebUiProfilePayload) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Synchronously registers inline canvas HTML/SVG in memory so WebViewClient.shouldInterceptRequest
     * can serve it cleanly inside a sandboxed <iframe sandbox="allow-scripts"> without TrustedHTML blocks.
     */
    @JavascriptInterface
    fun registerInlineCanvas(key: String, type: String, code: String): Boolean {
        if (!trustedOriginProvider()) return false
        InlineCanvasStore.put(key, type, code)
        return true
    }

    @JavascriptInterface
    fun onCanvasesDetected(rawJson: String) {
        mainHandler.post {
            if (!trustedOriginProvider()) return@post
            runCatching {
                val root = JSONObject(rawJson)
                val url = root.optString("url", "https://gemini.google.com/app")
                val arr = root.optJSONArray("items") ?: return@post
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val code = obj.optString("code")
                        if (code.isBlank()) continue
                        add(
                            DetectedCanvasPayload(
                                url = obj.optString("url", url),
                                title = obj.optString("title", "Canvas"),
                                type = obj.optString("type", "HTML"),
                                code = code
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) onCanvasesDetected(list)
            }
        }
    }

    @JavascriptInterface
    fun onOpenCanvas(rawJson: String) {
        mainHandler.post {
            if (!trustedOriginProvider()) return@post
            runCatching {
                val obj = JSONObject(rawJson)
                val code = obj.optString("code")
                if (code.isBlank()) return@post
                onOpenCanvas(
                    DetectedCanvasPayload(
                        url = obj.optString("url", "https://gemini.google.com/app"),
                        title = obj.optString("title", "Canvas"),
                        type = obj.optString("type", "HTML"),
                        code = code
                    )
                )
            }
        }
    }

    @JavascriptInterface
    fun onWebUiProfile(rawJson: String) {
        mainHandler.post {
            if (!trustedOriginProvider()) return@post
            runCatching {
                val obj = JSONObject(rawJson)
                val hash = obj.optString("versionHash")
                if (hash.isBlank()) return@post
                onWebUiProfile(
                    WebUiProfilePayload(
                        versionHash = hash,
                        detectedTheme = obj.optString("detectedTheme", "dark"),
                        detectedBgHex = obj.optString("detectedBgHex", "#0A0D14"),
                        detectedAccentHex = obj.optString("detectedAccentHex", "#4FD1FF"),
                        composerSelector = obj.optString("composerSelector", "none"),
                        codeBlockSelector = obj.optString("codeBlockSelector", "none")
                    )
                )
            }
        }
    }
}
