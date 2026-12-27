package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.local.CanvasBackdrop
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SyncEmerald
import com.example.webview.SandboxedCanvasHtml

@Composable
fun ArtifactTypeBadge(
    type: String,
    modifier: Modifier = Modifier
) {
    val isSvg = type.equals("SVG", ignoreCase = true)
    val tint = if (isSvg) IndigoPulse else MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f))
    ) {
        Text(
            text = if (isSvg) "SVG" else "HTML",
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SyncStatusDot(
    synced: Boolean,
    label: String,
    modifier: Modifier = Modifier
) {
    val dotColor = if (synced) SyncEmerald else MaterialTheme.colorScheme.secondary
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun StudioEmptyState(
    @DrawableRes imageRes: Int,
    imageContentDescription: String,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(imageRes)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurfaceElevated,
            border = BorderStroke(1.dp, ObsidianHairline)
        ) {
            AsyncImage(
                model = imageRes,
                contentDescription = imageContentDescription,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Strictly isolated preview WebView: zero JavascriptInterface bridge,
 * no file/content access, no cookie sharing, blocks external navigation.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxedCanvasWebView(
    artifactType: String,
    sourceCode: String,
    backdrop: CanvasBackdrop,
    jsEnabled: Boolean,
    mobileViewport: Boolean = true,
    replayNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    val htmlDocument = remember(artifactType, sourceCode, backdrop, mobileViewport, replayNonce) {
        SandboxedCanvasHtml.buildDocument(
            artifactType = artifactType,
            sourceCode = sourceCode,
            backdrop = backdrop,
            mobileViewport = mobileViewport
        )
    }

    AndroidView(
        modifier = modifier.background(Color(0xFF0A0D14)),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = jsEnabled
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = false
                    displayZoomControls = false
                    setSupportZoom(true)
                    setSupportMultipleWindows(false)
                }
                setBackgroundColor(android.graphics.Color.parseColor("#0A0D14"))
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase()
                        return scheme != "data" && scheme != "about"
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        return true
                    }
                }
            }
        },
        update = { webView ->
            webView.settings.javaScriptEnabled = jsEnabled
            val tagKey = "$replayNonce::${htmlDocument.hashCode()}::$jsEnabled"
            if (webView.tag != tagKey) {
                webView.tag = tagKey
                webView.loadDataWithBaseURL(
                    "about:blank",
                    htmlDocument,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}
