package archive.portmarty.connect.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.gms.ads.identifier.AdvertisingIdClient
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import android.util.Base64
import java.security.spec.MGF1ParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.OAEPParameterSpec
import kotlin.coroutines.resume

class GhvmrktOverlayRepository(
    context: Context,
    private val coroutineDispatcher: CoroutineDispatcher,
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = createPrefs()

    private fun createPrefs(): SharedPreferences = try {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        appContext.getSharedPreferences(PREFS_NAME + "_plain", Context.MODE_PRIVATE)
    }

    val connectionState: Flow<Boolean> = callbackFlow {
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        if (cm == null) {
            trySend(true)
            awaitClose { }
            return@callbackFlow
        }
        val networks = mutableSetOf<Network>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networks += network
                trySend(true)
            }

            override fun onLost(network: Network) {
                networks -= network
                trySend(networks.isNotEmpty())
            }
        }
        val active = cm.getNetworkCapabilities(cm.activeNetwork)
        trySend(active?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
        cm.registerNetworkCallback(
            NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build(),
            callback,
        )
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /** Returns the previously saved profile data payload, or null on first launch. */
    fun getProfileData(): String? = prefs.getString(PROFILE_DATA_KEY, null)

    /** Persists the profile data payload after a successful bridge exchange. */
    fun saveProfileData(data: String) {
        prefs.edit().putString(PROFILE_DATA_KEY, data).apply()
    }

    fun getLanguageAndTimeZone(): Pair<String, String> =
        Locale.getDefault().toLanguageTag() to TimeZone.getDefault().id

    suspend fun getDeviceId(): String = withContext(coroutineDispatcher) {
        try {
            val info = AdvertisingIdClient.getAdvertisingIdInfo(appContext)
            if (info.isLimitAdTrackingEnabled) "" else info.id.orEmpty()
        } catch (e: Exception) {
            ""
        }
    }

    suspend fun getFcmToken(): String = try {
        kotlinx.coroutines.withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                try {
                    FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                        if (!cont.isActive) return@addOnCompleteListener
                        cont.resume(runCatching { task.result.orEmpty() }.getOrDefault(""))
                    }
                } catch (e: Exception) {
                    cont.resume("")
                }
            }
        }.orEmpty()
    } catch (e: Exception) {
        ""
    }

    fun encryptDevicePayload(data: Map<String, Any>, publicKeyBase64: String): String {
        if (publicKeyBase64.isEmpty()) return ""
        return try {
            val payload = JSONObject().apply { data.forEach { (k, v) -> put(k, v) } }
                .toString().toByteArray(Charsets.UTF_8)

            val aesKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }

            val gcm = Cipher.getInstance("AES/GCM/NoPadding")
            gcm.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
            val ct = gcm.doFinal(payload)

            val publicKey = KeyFactory.getInstance("RSA")
                .generatePublic(X509EncodedKeySpec(Base64.decode(publicKeyBase64, Base64.DEFAULT)))
            val rsa = Cipher.getInstance("RSA/ECB/OAEPPadding")
            rsa.init(
                Cipher.ENCRYPT_MODE, publicKey,
                OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)
            )
            val wrappedKey = rsa.doFinal(aesKey)

            val envelope = JSONObject().apply {
                put("k", Base64.encodeToString(wrappedKey, Base64.NO_WRAP))
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
            }.toString()
            Base64.encodeToString(envelope.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        } catch (e: Exception) {
            ""
        }
    }

    private companion object {
        const val TOKEN_TIMEOUT_MS = 5_000L
        const val PREFS_NAME = "avmct_prefs"
        const val PROFILE_DATA_KEY = "avmct_profile_data"
    }
}
