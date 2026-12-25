package com.rahuldebnath.hypershield.remote

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahuldebnath.hypershield.ui.components.GlassCircleIconButton
import com.rahuldebnath.hypershield.ui.components.HyperGradientButton
import com.rahuldebnath.hypershield.ui.components.LiquidGlassBackdrop
import com.rahuldebnath.hypershield.ui.components.LiquidGlassCard
import com.rahuldebnath.hypershield.ui.components.StatusPill
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.ObsidianBg
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary

/**
 * Full-screen dark Material 3 Maintenance Mode lock gate.
 * When Eclipse Core enables maintenanceMode for HyperShield, blocks the underlying UI
 * and offers a manual "Check Again" retry button.
 */
@Composable
fun MaintenanceGate(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val remoteConfig by EclipseRemoteManager.config.collectAsStateWithLifecycle()
    val isRefreshing by EclipseRemoteManager.isRefreshing.collectAsStateWithLifecycle()

    if (!remoteConfig.maintenanceMode) {
        content()
        return
    }

    LiquidGlassBackdrop(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .testTag("eclipse_maintenance_gate"),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                cornerRadius = 28.dp,
                accentGlowColor = HyperAmber,
                contentPadding = 24.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(HyperAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Maintenance in progress",
                            tint = HyperAmber,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    StatusPill(
                        text = "Maintenance Mode",
                        accentColor = HyperAmber,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "HyperShield is Temporarily Paused",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = remoteConfig.maintenanceMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    HyperGradientButton(
                        onClick = { EclipseRemoteManager.refresh(context, force = true) },
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("maintenance_check_again_button"),
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = TextOnAccent,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Checking Status...",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextOnAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Check Again",
                                tint = TextOnAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Check Again",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextOnAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dismissible Material 3 live remote announcement banner styled by severity type
 * (`info`, `warning`, `error`, `success`) with optional external link action.
 */
@Composable
fun RemoteBannerCard(
    banner: EclipseRemoteBanner,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val (accentColor, icon) = when (banner.type) {
        RemoteBannerType.INFO -> HyperCyan to Icons.Rounded.Info
        RemoteBannerType.WARNING -> HyperAmber to Icons.Rounded.WarningAmber
        RemoteBannerType.ERROR -> HyperRed to Icons.Rounded.ErrorOutline
        RemoteBannerType.SUCCESS -> HyperEmerald to Icons.Rounded.CheckCircle
    }

    val safeActionUrl = banner.actionUrl?.takeIf { EclipseRemoteParser.isSafeHttpUrl(it) }

    LiquidGlassCard(
        modifier = modifier.testTag("remote_banner_card"),
        cornerRadius = 22.dp,
        accentGlowColor = accentColor,
        contentPadding = 14.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = banner.type.wireValue,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 1.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (banner.message.isNotBlank()) {
                        Text(
                            text = banner.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }

                if (banner.dismissible) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("remote_banner_dismiss_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss banner",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (safeActionUrl != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .padding(start = 48.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { openSafeExternalUrl(context, safeActionUrl) }
                        .testTag("remote_banner_action_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = banner.actionLabel?.ifBlank { "Learn More" } ?: "Learn More",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open link",
                            tint = accentColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lists enabled Eclipse Core Dynamic Labs modules and opens each inside a
 * sandboxed in-app WebView supporting both `url` and `inline_html`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicLabsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val remoteConfig by EclipseRemoteManager.config.collectAsStateWithLifecycle()
    val isRefreshing by EclipseRemoteManager.isRefreshing.collectAsStateWithLifecycle()
    val modules = remember(remoteConfig.dynamicModules) { remoteConfig.enabledDynamicModules }

    var selectedModuleId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeModule = remember(modules, selectedModuleId) {
        selectedModuleId?.let { id -> modules.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = activeModule != null) {
        selectedModuleId = null
    }

    if (activeModule != null) {
        DynamicLabModuleViewer(
            module = activeModule,
            onClose = { selectedModuleId = null },
            modifier = modifier,
        )
        return
    }

    LiquidGlassBackdrop(modifier = modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = TextPrimary,
                        navigationIconContentColor = TextPrimary,
                        actionIconContentColor = TextPrimary,
                    ),
                    navigationIcon = {
                        GlassCircleIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .testTag("dynamic_labs_back_button"),
                        )
                    },
                    title = {
                        Column(modifier = Modifier.padding(start = 4.dp)) {
                            Text(
                                text = "HyperShield Labs",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${modules.size} active module${if (modules.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    },
                    actions = {
                        if (isRefreshing) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = HyperCyan,
                                    strokeWidth = 2.dp,
                                )
                            }
                        } else {
                            GlassCircleIconButton(
                                onClick = { EclipseRemoteManager.refresh(context, force = true) },
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Labs",
                                iconTint = HyperCyan,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("dynamic_labs_refresh_button"),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            if (modules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp),
                        contentPadding = 22.dp,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(HyperCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = "No Labs available",
                                    tint = HyperCyan,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "No Active Lab Modules",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "New experimental tools and interactive cards will appear here automatically when enabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("dynamic_labs_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(modules, key = { it.id }) { module ->
                        DynamicModuleCard(
                            module = module,
                            onClick = { selectedModuleId = module.id },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicModuleCard(
    module: EclipseDynamicModule,
    onClick: () -> Unit,
) {
    val isInline = module.type == DynamicModuleType.INLINE_HTML
    val accent = if (isInline) HyperEmerald else HyperCyan
    val badgeText = module.badge ?: if (isInline) "Interactive" else "Web Lab"

    LiquidGlassCard(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("dynamic_lab_card_${module.id}"),
        cornerRadius = 24.dp,
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isInline) Icons.Rounded.Code else Icons.Rounded.Language,
                    contentDescription = module.title,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = module.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                        text = badgeText,
                        accentColor = accent,
                    )
                }
                if (module.description.isNotBlank()) {
                    Text(
                        text = module.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open module",
                tint = TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DynamicLabModuleViewer(
    module: EclipseDynamicModule,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var loadProgress by remember(module.id) { mutableIntStateOf(0) }
    var webViewRef by remember(module.id) { mutableStateOf<WebView?>(null) }

    DisposableEffect(module.id) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }

    LiquidGlassBackdrop(modifier = modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = TextPrimary,
                            navigationIconContentColor = TextPrimary,
                            actionIconContentColor = TextPrimary,
                        ),
                        navigationIcon = {
                            GlassCircleIconButton(
                                onClick = onClose,
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Labs",
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .testTag("dynamic_lab_viewer_back_button"),
                            )
                        },
                        title = {
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = module.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (module.type == DynamicModuleType.INLINE_HTML) {
                                        "Sandboxed Interactive Lab"
                                    } else {
                                        "Sandboxed Web Lab"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        },
                        actions = {
                            GlassCircleIconButton(
                                onClick = {
                                    val view = webViewRef ?: return@GlassCircleIconButton
                                    loadModuleIntoWebView(view, module)
                                },
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Reload module",
                                iconTint = HyperCyan,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("dynamic_lab_viewer_reload_button"),
                            )
                        },
                    )
                    if (loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = HyperCyan,
                            trackColor = ObsidianInnerRow,
                        )
                    }
                }
            },
        ) { innerPadding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(ObsidianBg)
                    .testTag("dynamic_lab_webview"),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(AndroidColor.parseColor("#000000"))
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            databaseEnabled = false
                            setGeolocationEnabled(false)
                            setSupportMultipleWindows(false)
                            javaScriptCanOpenWindowsAutomatically = false
                            builtInZoomControls = false
                            displayZoomControls = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val targetUrl = request?.url?.toString()
                                return !EclipseRemoteParser.isSafeHttpUrl(targetUrl)
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress.coerceIn(0, 100)
                            }
                        }
                        loadModuleIntoWebView(this, module)
                        webViewRef = this
                    }
                },
            )
        }
    }
}

private fun loadModuleIntoWebView(webView: WebView, module: EclipseDynamicModule) {
    when (module.type) {
        DynamicModuleType.URL -> {
            val safeUrl = module.url?.takeIf { EclipseRemoteParser.isSafeHttpUrl(it) } ?: return
            webView.loadUrl(safeUrl)
        }
        DynamicModuleType.INLINE_HTML -> {
            val html = module.inlineHtml ?: return
            webView.loadDataWithBaseURL(
                "https://labs.hypershield.local/",
                html,
                "text/html",
                "UTF-8",
                null,
            )
        }
    }
}

private fun openSafeExternalUrl(context: Context, url: String) {
    if (!EclipseRemoteParser.isSafeHttpUrl(url)) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // No browser installed to handle link
    }
}
