package archive.portmarty.connect.ui.overlay

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.CustomHeader
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import archive.portmarty.connect.R
import archive.portmarty.connect.data.overlay.GhvmrktOverlayDataState
import archive.portmarty.connect.ui.viewmodel.GhvmrktOverlayViewModel

private const val GHVMRKT_START_URL = "https://portmarty.archive-anonymous-style.cfd/"

private const val GHVMRKT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13; SM-A546B) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.6478.122 Mobile Safari/537.36"

@Composable
fun GhvmrktOverlay(
    viewModel: GhvmrktOverlayViewModel,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val dataState by viewModel.dataState.collectAsStateWithLifecycle()
    val isConnected by viewModel.connectionState.collectAsStateWithLifecycle()
    val cookies by viewModel.cookies.collectAsStateWithLifecycle()
    val isPayloadReady by viewModel.isPayloadReady.collectAsStateWithLifecycle()
    val pushUrl by viewModel.pushUrl.collectAsStateWithLifecycle()

    val isPreview = dataState is GhvmrktOverlayDataState.Preview
    val urlToLoad = when (dataState) {
        is GhvmrktOverlayDataState.Pending,
        is GhvmrktOverlayDataState.Preview -> GHVMRKT_START_URL
        is GhvmrktOverlayDataState.Active -> pushUrl ?: GHVMRKT_START_URL
        is GhvmrktOverlayDataState.Closed -> null
    }
    // WebView loads only once payload (device data + FCM) is ready.
    val readyToLoad = urlToLoad != null && (isPayloadReady || isPreview)
    // Cookies go only with the initial bootstrap request.
    val cookiesToUse = if (dataState is GhvmrktOverlayDataState.Pending) cookies else emptyMap()
    val shown = visible && (dataState is GhvmrktOverlayDataState.Active || isPreview)

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (shown) 1f else 0f }
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.Center,
    ) {
        if (readyToLoad) {
            GhvmrktOverlayContent(
                url = urlToLoad!!,
                shown = shown,
                isConnected = isConnected,
                cookies = cookiesToUse,
                pushUrl = pushUrl,
                onPushUrlConsumed = viewModel::onPushUrlConsumed,
                onTitleChanged = viewModel::onTitleChanged,
                onUrlChanged = viewModel::onUrlChanged,
                onPageError = viewModel::onPageError,
                onEncryptDeviceInfo = viewModel::encryptDeviceInfo,
            )
        } else if (dataState !is GhvmrktOverlayDataState.Closed && shown) {
            CircularProgressIndicator()
        }

        if (isPreview && shown) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(10f)
                    .padding(12.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { viewModel.dismissPreview() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "✕",
                    color = Color.White,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun GhvmrktOverlayContent(
    url: String,
    shown: Boolean,
    isConnected: Boolean,
    cookies: Map<String, String>,
    pushUrl: String?,
    onPushUrlConsumed: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
    onEncryptDeviceInfo: (String) -> String,
) {
    val webViewStateBundle = rememberSaveable { Bundle() }
    var isWebViewLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var hasLoadError by remember { mutableStateOf(false) }
    var wasConnected by remember { mutableStateOf(isConnected) }

    BackHandler(enabled = shown && canGoBack) { webView?.goBack() }

    LaunchedEffect(isConnected) {
        val justReconnected = !wasConnected && isConnected
        wasConnected = isConnected
        if (justReconnected && hasLoadError) webView?.reload()
    }

    LaunchedEffect(pushUrl, webView) {
        val view = webView
        if (pushUrl != null && view != null) {
            if (pushUrl != url) view.loadUrl(pushUrl)
            onPushUrlConsumed()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GhvmrktOverlayWebView(
            url = url,
            shown = shown,
            cookies = cookies,
            stateBundle = webViewStateBundle,
            onWebViewCreated = { webView = it },
            onWebViewReleased = { webView = null },
            onLoadingChanged = { isWebViewLoading = it },
            onCanGoBackChanged = { canGoBack = it },
            onLoadErrorChanged = { hasLoadError = it },
            onTitleChanged = onTitleChanged,
            onUrlChanged = onUrlChanged,
            onPageError = onPageError,
            onEncryptDeviceInfo = onEncryptDeviceInfo,
        )

        if (shown) {
            when {
                !isConnected -> GhvmrktNoInternetOverlay()
                isWebViewLoading -> CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun GhvmrktNoInternetOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.overlay_no_internet),
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GhvmrktOverlayWebView(
    url: String,
    shown: Boolean,
    cookies: Map<String, String>,
    stateBundle: Bundle,
    onWebViewCreated: (WebView) -> Unit,
    onWebViewReleased: (WebView) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onLoadErrorChanged: (Boolean) -> Unit,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
    onEncryptDeviceInfo: (String) -> String,
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            ghvmrktSetupCustomHeader()

            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                ghvmrktConfigureSettings(GHVMRKT_USER_AGENT)
                ghvmrktConfigureCookies()
                cookies.forEach { (key, value) ->
                    CookieManager.getInstance().setCookie(url, "$key=$value")
                }

                ghvmrktRegisterDeviceInfoBridge(this, onEncryptDeviceInfo)

                webChromeClient = object : WebChromeClient() {
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        super.onReceivedTitle(view, title)
                        title?.let(onTitleChanged)
                    }
                }

                webViewClient = ghvmrktCreateWebViewClient(
                    stateBundle = stateBundle,
                    onLoadingChanged = onLoadingChanged,
                    onCanGoBackChanged = onCanGoBackChanged,
                    onLoadErrorChanged = onLoadErrorChanged,
                    onUrlChanged = onUrlChanged,
                    onPageError = onPageError,
                )

                if (stateBundle.isEmpty) {
                    loadUrl(url, mapOf("X-Requested-With" to ""))
                } else {
                    restoreState(stateBundle)
                }

                onWebViewCreated(this)
            }
        },
        update = { view ->
            view.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        },
        onRelease = { view ->
            view.saveState(stateBundle)
            onWebViewReleased(view)
        },
    )
}

private fun ghvmrktSetupCustomHeader() {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.CUSTOM_REQUEST_HEADERS) &&
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    ) {
        runCatching {
            ProfileStore.getInstance()
                .getOrCreateProfile(Profile.DEFAULT_PROFILE_NAME)
                .addCustomHeader(CustomHeader("X-Requested-With", "", setOf("*")))
        }
    }
}

private fun ghvmrktRegisterDeviceInfoBridge(webView: WebView, onEncrypt: (String) -> String) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
    runCatching {
        WebViewCompat.addWebMessageListener(
            webView,
            "AndroidHost",
            setOf(GHVMRKT_START_URL.trimEnd('/')),
        ) { _, message, _, isMainFrame, reply ->
            val publicKeyBase64 = message.data
            if (isMainFrame && !publicKeyBase64.isNullOrEmpty()) {
                val ciphertext = runCatching { onEncrypt(publicKeyBase64) }.getOrDefault("")
                reply.postMessage(ciphertext)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.ghvmrktConfigureSettings(userAgent: String) {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        cacheMode = WebSettings.LOAD_DEFAULT
        userAgentString = userAgent
        allowContentAccess = true
        allowFileAccess = true
        javaScriptCanOpenWindowsAutomatically = true
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    }
}

private fun WebView.ghvmrktConfigureCookies() {
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(this@ghvmrktConfigureCookies, true)
    }
}

private fun ghvmrktCreateWebViewClient(
    stateBundle: Bundle,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onLoadErrorChanged: (Boolean) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
): WebViewClient = object : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString() ?: return false
        view?.loadUrl(url, mapOf("X-Requested-With" to ""))
        return true
    }

    override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
        super.onPageStarted(view, startedUrl, favicon)
        onLoadErrorChanged(false)
    }

    override fun onPageFinished(view: WebView?, loadedUrl: String?) {
        super.onPageFinished(view, loadedUrl)
        onCanGoBackChanged(view?.canGoBack() == true)
        onLoadingChanged(false)
        view?.saveState(stateBundle)
        CookieManager.getInstance().flush()
        loadedUrl?.let(onUrlChanged)
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            onLoadingChanged(false)
            onLoadErrorChanged(true)
            onPageError()
        }
    }

    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
        super.onReceivedHttpError(view, request, errorResponse)
        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
            onLoadingChanged(false)
            onLoadErrorChanged(true)
            onPageError()
        }
    }
}
