package com.weberbox.pifire.core.remoteconfig

import android.content.Context
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigFetchThrottledException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.weberbox.pifire.BuildConfig
import com.weberbox.pifire.R
import com.weberbox.pifire.core.constants.AppConfig
import com.weberbox.pifire.core.data.util.readJsonFromAssets
import com.weberbox.pifire.core.ui.util.DialogAction
import com.weberbox.pifire.core.ui.util.DialogController
import com.weberbox.pifire.core.ui.util.DialogEvent
import com.weberbox.pifire.core.ui.util.UiText
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class RemoteConfigRepoImpl @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val remoteConfig: FirebaseRemoteConfig,
    private val json: Json,
) : RemoteConfigRepo {
    private val configSettings = FirebaseRemoteConfigSettings.Builder()
        .setFetchTimeoutInSeconds(15)
        .setMinimumFetchIntervalInSeconds(if (AppConfig.DEBUG) 0 else 3600)
        .build()

    // Several callers ask for configs at once on startup; they share one fetch instead of each
    // running its own retries, which gets the client throttled.
    private val fetchMutex = Mutex()
    private var bundledConfigs: Map<String, String>? = null
    private var lastFetch: Pair<TimeMark, Boolean>? = null

    private var fetchErrorShown = false

    override suspend fun fetchServerSupportRule(): ServerSupportRule? {
        val key = AppConfig.SERVER_SUPPORT_CONFIG
        fetchAndActivate(key = key)

        return decodeConfig<ServerSupportConfigData>(key = key)
            ?.ruleFor(appVersionCode = BuildConfig.VERSION_CODE)
    }

    override suspend fun fetchAppUpdateConfig(): AppUpdateConfigData? {
        val key = AppConfig.APP_UPDATE_CONFIG
        // Updates are checked again on every return to the app; tell the user only once.
        if (!fetchAndActivate(key = key) && !fetchErrorShown) {
            fetchErrorShown = true
            showFirebaseErrorDialog()
        }

        return decodeConfig<AppUpdateConfigData>(key = key)
    }

    override suspend fun fetchFeatureSupportConfig(): Map<String, RemoteFeatureConfigData> {
        val key = AppConfig.FEATURE_SUPPORT_CONFIG
        fetchAndActivate(key = key)

        return decodeConfig<List<FeatureFlagsConfig>>(key = key)
            ?.firstOrNull() ?: emptyMap()
    }

    // Returns false when the fetch failed; the last activated or bundled values stay in use.
    private suspend fun fetchAndActivate(key: String): Boolean = fetchMutex.withLock {
        lastFetch?.let { (mark, success) ->
            if (mark.elapsedNow() < FETCH_REUSE_WINDOW) return@withLock success
        }
        val success = try {
            setUpOnce()
            withRetryBackoff {
                remoteConfig.fetchAndActivate().await().also { activated ->
                    if (!activated) Timber.d("No new Remote Config values")
                }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline, DNS or Firebase outages are the device's network, not an app bug: a breadcrumb only.
            Timber.w(e, "Firebase fetch failed for $key, using local values")
            false
        }
        lastFetch = TimeSource.Monotonic.markNow() to success
        success
    }

    // setDefaultsAsync replaces the whole defaults map, so every key is set in one call.
    private suspend fun setUpOnce() {
        if (bundledConfigs != null) return
        remoteConfig.setConfigSettingsAsync(configSettings).await()
        val bundled = loadBundledConfigs()
        remoteConfig.setDefaultsAsync(bundled).await()
        bundledConfigs = bundled
    }

    private suspend fun bundledConfig(key: String): String =
        (bundledConfigs ?: loadBundledConfigs().also { bundledConfigs = it }).getValue(key)

    private suspend fun loadBundledConfigs(): Map<String, String> = BUNDLED_ASSETS.mapValues { (_, fileName) ->
        readJsonFromAssets(fileName = fileName, context = appContext)
    }

    // A blank value means nothing is activated yet; a malformed one falls back to the bundled asset.
    private suspend inline fun <reified T> decodeConfig(key: String): T? {
        val bundled = bundledConfig(key)
        val remote = remoteConfig.getString(key)
        if (remote.isNotBlank()) {
            try {
                return json.decodeFromString<T>(remote)
            } catch (e: IllegalArgumentException) {
                Timber.e(e, "Remote Config decode failed for $key, using bundled defaults")
            }
        }
        return try {
            json.decodeFromString<T>(bundled)
        } catch (e: IllegalArgumentException) {
            Timber.e(e, "Bundled config decode failed for $key")
            null
        }
    }

    private suspend fun showFirebaseErrorDialog() {
        DialogController.sendEvent(
            event = DialogEvent(
                title = UiText(R.string.dialog_firebase_failed_title),
                message = UiText(R.string.dialog_firebase_failed_message),
                dismissible = false,
                positiveAction = DialogAction(
                    buttonText = UiText(R.string.close),
                ),
            ),
        )
    }

    private suspend fun <T> withRetryBackoff(
        maxRetries: Int = 3,
        baseDelayMillis: Long = 1000,
        block: suspend () -> T,
    ): T {
        repeat(maxRetries) { attempt ->
            try {
                return block()
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()

                // Retrying while throttled only extends the throttle.
                if (attempt == maxRetries - 1 || e is FirebaseRemoteConfigFetchThrottledException) {
                    throw e
                }

                val backoff = baseDelayMillis * (2.0.pow(attempt.toDouble())).toLong()
                Timber.w(e, "Retry attempt ${attempt + 1} failed, retrying in $backoff ms")
                delay(backoff.milliseconds)
            }
        }
        error("Unreachable") // compiler safety
    }

    private companion object {
        val FETCH_REUSE_WINDOW = 30.seconds
        val BUNDLED_ASSETS = mapOf(
            AppConfig.SERVER_SUPPORT_CONFIG to "config_server_support_v2.json",
            AppConfig.APP_UPDATE_CONFIG to "config_app_update_v2.json",
            AppConfig.FEATURE_SUPPORT_CONFIG to "config_feature_support.json",
        )
    }
}
