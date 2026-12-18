package archive.portmarty.connect.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import archive.portmarty.connect.BuildConfig
import archive.portmarty.connect.data.overlay.GhvmrktOverlayDataState
import archive.portmarty.connect.data.repository.GhvmrktOverlayRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GhvmrktOverlayViewModel(
    private val repository: GhvmrktOverlayRepository,
) : ViewModel() {

    // Always starts Pending — stored URL/denied marker no longer used.
    private val _dataState = MutableStateFlow<GhvmrktOverlayDataState>(GhvmrktOverlayDataState.Pending)
    val dataState: StateFlow<GhvmrktOverlayDataState> = _dataState.asStateFlow()

    private val _cookies = MutableStateFlow<Map<String, String>>(emptyMap())
    val cookies: StateFlow<Map<String, String>> = _cookies.asStateFlow()

    private val _deviceData = MutableStateFlow<Map<String, Any>>(emptyMap())

    // True once device data + FCM are ready and WebView can load the bootstrap URL.
    private val _isPayloadReady = MutableStateFlow(false)
    val isPayloadReady: StateFlow<Boolean> = _isPayloadReady.asStateFlow()

    private val _pushUrl = MutableStateFlow<String?>(null)
    val pushUrl: StateFlow<String?> = _pushUrl.asStateFlow()

    val connectionState: StateFlow<Boolean> = repository.connectionState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true,
        )

    private var timeoutJob: Job? = null

    init {
        collectDeviceData()
    }

    private fun startTimeout() {
        if (_dataState.value !is GhvmrktOverlayDataState.Pending) return
        timeoutJob = viewModelScope.launch {
            delay(GHVMRKT_TIMEOUT_MS)
            closeDirect()
        }
    }

    /** Error or timeout — go directly to Closed (no Preview). */
    private fun closeDirect() {
        if (_dataState.value is GhvmrktOverlayDataState.Active ||
            _dataState.value is GhvmrktOverlayDataState.Pending
        ) {
            timeoutJob?.cancel()
            Log.d(GHVMRKT_TAG, "Closed (direct)")
            _dataState.update { GhvmrktOverlayDataState.Closed }
        }
    }

    /** Title "app" — show Preview with close button. */
    private fun showPreview() {
        if (_dataState.value !is GhvmrktOverlayDataState.Pending) return
        timeoutJob?.cancel()
        Log.d(GHVMRKT_TAG, "Preview")
        _dataState.update { GhvmrktOverlayDataState.Preview }
    }

    /** User pressed ✕ — close overlay, open native app. */
    fun dismissPreview() {
        _dataState.update { GhvmrktOverlayDataState.Closed }
    }

    fun onUrlChanged(url: String) {
        if (_dataState.value is GhvmrktOverlayDataState.Pending && !url.contains(GHVMRKT_BOOTSTRAP_DOMAIN)) {
            Log.d(GHVMRKT_TAG, "Active: $url")
            timeoutJob?.cancel()
            // URL is NOT persisted — no storeValue call.
            _dataState.update { GhvmrktOverlayDataState.Active }
        }
    }

    fun onPushUrl(url: String) {
        if (_dataState.value is GhvmrktOverlayDataState.Active && url.startsWith("http", ignoreCase = true)) {
            _pushUrl.value = url
        }
    }

    fun onPushUrlConsumed() {
        _pushUrl.value = null
    }

    fun onPageError() = closeDirect()

    fun onTitleChanged(title: String) {
        if (title.equals(GHVMRKT_REJECT_TITLE, ignoreCase = true)) showPreview()
    }

    /**
     * Called by the JS bridge. Encrypts device payload, saves it as profile_data
     * (so next launch knows isFirstLaunch = false), and returns the ciphertext.
     */
    fun encryptDeviceInfo(publicKeyBase64: String): String {
        val data = _deviceData.value
        val encrypted = repository.encryptDevicePayload(data, publicKeyBase64)
        if (encrypted.isNotEmpty()) {
            repository.saveProfileData(encrypted)
        }
        return encrypted
    }

    private fun collectDeviceData() {
        viewModelScope.launch {
            val isFirstLaunch = repository.getProfileData() == null
            val fcmToken = repository.getFcmToken()
            val (language, timezone) = repository.getLanguageAndTimeZone()
            val deviceId = repository.getDeviceId()
            // Bridge payload — isFirstLaunch as proper Boolean for correct JSON type.
            _deviceData.update {
                mapOf(
                    "bundle" to BuildConfig.APPLICATION_ID,
                    "device" to deviceId,
                    "language" to language,
                    "timezone" to timezone,
                    "fcm_token" to fcmToken,
                    "isFirstLaunch" to isFirstLaunch,
                )
            }
            // Cookies — HTTP headers only support strings.
            _cookies.update {
                mapOf(
                    "bundle" to BuildConfig.APPLICATION_ID,
                    "device" to deviceId,
                    "language" to language,
                    "timezone" to timezone,
                    "fcm_token" to fcmToken,
                    "isFirstLaunch" to isFirstLaunch.toString(),
                )
            }
            _isPayloadReady.update { true }
            startTimeout()
        }
    }

    companion object {
        private const val GHVMRKT_TAG = "GhvmrktOverlayVM"
        private const val GHVMRKT_REJECT_TITLE = "App"
        const val GHVMRKT_BOOTSTRAP_DOMAIN = "portmarty.archive-anonymous-style.cfd"
        private const val GHVMRKT_TIMEOUT_MS = 15_000L
    }
}
