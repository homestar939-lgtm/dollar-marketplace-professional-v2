package com.dollar.marketplace.b2b

import android.content.Context
import android.content.SharedPreferences
import com.dollar.marketplace.BuildConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** سطر سلة محلي — الأسعار تُحسب على الخادم دائماً، وما هنا للعرض فقط. */
data class B2bCartLine(val product: B2bProduct, val quantity: Int)

/**
 * حالة التطبيق: الجلسة، شاشات الترحيب، والسلة.
 * - "شوهدت الشاشات" تُحفظ في التخزين المحلي فلا تعود تظهر بعد الإكمال.
 * - الجلسة تُحفظ لتُستعاد عند فتح التطبيق من جديد.
 */
class B2bState(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("dollar_b2b_session", Context.MODE_PRIVATE)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var onboardingSeen by mutableStateOf(prefs.getBoolean(KEY_ONBOARDING, false))
        private set

    var darkTheme by mutableStateOf(prefs.getBoolean(KEY_DARK_THEME, true))
        private set

    fun toggleTheme() {
        val next = !darkTheme
        darkTheme = next
        prefs.edit().putBoolean(KEY_DARK_THEME, next).apply()
    }

    var token by mutableStateOf(prefs.getString(KEY_TOKEN, null))
        private set

    var user by mutableStateOf<B2bUser?>(null)
        private set

    var bootstrapping by mutableStateOf(true)
        private set

    var busy by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val cart = mutableStateListOf<B2bCartLine>()

    var serverUrl by mutableStateOf(prefs.getString(KEY_SERVER_URL, BuildConfig.API_BASE_URL).orEmpty())
        private set
    var serverSettingsOpen by mutableStateOf(serverUrl.isBlank())
        private set

    val api = B2bApi(tokenProvider = { token }, apiBaseUrlProvider = { serverUrl })
    val realtime = B2bRealtime({ serverUrl }) { token }
    var realtimeRefreshVersion by mutableIntStateOf(0)
        private set
    private var realtimeJob: Job? = null

    val isLoggedIn: Boolean get() = token != null && user != null

    fun startRealtime() {
        if (realtimeJob?.isActive == true || token.isNullOrBlank()) return
        realtimeJob = scope.launch {
            realtime.collect { realtimeRefreshVersion += 1 }
        }
    }

    fun stopRealtime() {
        realtimeJob?.cancel()
        realtimeJob = null
        realtime.updateDisconnected()
    }

    fun clearError() {
        error = null
    }

    fun saveServerUrl(value: String) {
        val normalized = value.trim().trimEnd('/')
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            error = "أدخل عنواناً كاملاً يبدأ بـ http:// أو https://"
            return
        }
        if (normalized.contains("localhost") || normalized.contains("127.0.0.1")) {
            error = "أدخل عنوان IP الخاص بالخادم على شبكة Wi-Fi، وليس localhost"
            return
        }
        serverUrl = normalized
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        serverSettingsOpen = false
        error = null
        if (token?.isNotBlank() == true) {
            stopRealtime()
            startRealtime()
        }
    }

    fun openServerSettings() {
        serverSettingsOpen = true
    }

    fun closeServerSettings() {
        if (serverUrl.isNotBlank()) serverSettingsOpen = false
    }

    /** إتمام شاشات الترحيب: تُحفظ العلامة ثم يُنتقل للدخول. */
    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
        onboardingSeen = true
    }

    /** استعادة الجلسة عند الإقلاع: الرمز موجود؟ تحقق من صحته ثم اطلب المستخدم. */
    fun bootstrap() {
        scope.launch {
            val existing = token
            if (existing.isNullOrBlank()) {
                bootstrapping = false
                return@launch
            }
            try {
                user = api.me().user
                offlineWarning = null
            } catch (e: Exception) {
                if (isAuthFailure(e)) {
                    prefs.edit().remove(KEY_TOKEN).apply()
                    token = null
                    user = null
                    offlineWarning = null
                } else {
                    offlineWarning = arabicNetError(e)
                }
            } finally {
                bootstrapping = false
            }
        }
    }

    private fun persist(newToken: String, newUser: B2bUser) {
        prefs.edit().putString(KEY_TOKEN, newToken).apply()
        token = newToken
        user = newUser
        error = null
    }

    fun login(username: String, password: String) {
        scope.launch {
            busy = true
            error = null
            try {
                val result = api.login(username.trim(), password)
                persist(result.accessToken, result.user)
            } catch (e: Exception) {
                error = arabicNetError(e)
            } finally {
                busy = false
            }
        }
    }

    var info by mutableStateOf<String?>(null)
        private set

    fun clearInfo() {
        info = null
    }

    fun logout() {
        scope.launch {
            stopRealtime()
            runCatching { api.logout() }
            prefs.edit().remove(KEY_TOKEN).apply()
            token = null
            user = null
            cart.clear()
        }
    }

    /* --------------------------------- السلة --------------------------------- */

    fun addToCart(product: B2bProduct, quantity: Int = product.minimumOrderQuantity.coerceAtLeast(1)) {
        val safeQuantity = quantity.coerceAtLeast(product.minimumOrderQuantity.coerceAtLeast(1))
        val index = cart.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            val line = cart[index]
            cart[index] = line.copy(quantity = line.quantity + safeQuantity)
        } else {
            cart.add(B2bCartLine(product, safeQuantity))
        }
    }

    fun setQuantity(productId: String, quantity: Int) {
        val index = cart.indexOfFirst { it.product.id == productId }
        if (index >= 0) {
            if (quantity <= 0) cart.removeAt(index) else cart[index] = cart[index].copy(quantity = quantity)
        }
    }

    fun clearCart() = cart.clear()

    fun reportError(message: String) {
        error = message
    }

    var probing by mutableStateOf(false)
        private set
    var probe by mutableStateOf<B2bProbeResult?>(null)
        private set
    var offlineWarning by mutableStateOf<String?>(null)
        private set

    fun testConnection(candidate: String) {
        scope.launch {
            probing = true; probe = null
            probe = B2bConnectionProbe.test(candidate)
            probing = false
        }
    }

    fun clearProbe() { probe = null }

    fun retryBootstrap() {
        offlineWarning = null
        bootstrapping = true
        bootstrap()
    }

    private companion object {
        const val KEY_ONBOARDING = "onboarding_seen_v1"
        const val KEY_DARK_THEME = "dark_theme_enabled_v1"
        const val KEY_TOKEN = "session_token"
        const val KEY_SERVER_URL = "lan_server_url"
    }
}
