package com.weberbox.pifire.core.remoteconfig

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.weberbox.pifire.core.constants.AppConfig
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

class RemoteConfigRepoImplTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val remoteConfig = mockk<FirebaseRemoteConfig>(relaxed = true)
    private val context = mockk<Context>()
    private val defaults = slot<Map<String, Any>>()

    @Before
    fun setUp() {
        every { context.assets.open(any()) } answers {
            ASSETS.getValue(firstArg()).byteInputStream()
        }
        every { remoteConfig.setConfigSettingsAsync(any()) } returns Tasks.forResult(null)
        every { remoteConfig.setDefaultsAsync(capture(defaults)) } returns Tasks.forResult(null)
        every { remoteConfig.fetchAndActivate() } returns Tasks.forResult(true)
        every { remoteConfig.getString(any()) } returns ""
    }

    private fun repo() = RemoteConfigRepoImpl(appContext = context, remoteConfig = remoteConfig, json = json)

    @Test
    fun `defaults for every key are set in one call`() = runTest {
        repo().fetchFeatureSupportConfig()

        verify(exactly = 1) { remoteConfig.setDefaultsAsync(any<Map<String, Any>>()) }
        assertEquals(
            setOf(AppConfig.SERVER_SUPPORT_CONFIG, AppConfig.APP_UPDATE_CONFIG, AppConfig.FEATURE_SUPPORT_CONFIG),
            defaults.captured.keys,
        )
    }

    @Test
    fun `a blank remote value decodes the bundled config`() = runTest {
        every { remoteConfig.fetchAndActivate() } returns Tasks.forException(IOException("offline"))

        val repo = repo()

        assertNotNull(repo.fetchAppUpdateConfig())
        assertEquals(setOf("feature"), repo.fetchFeatureSupportConfig().keys)
    }

    @Test
    fun `concurrent callers share one fetch`() = runTest {
        val repo = repo()

        val a = async { repo.fetchFeatureSupportConfig() }
        val b = async { repo.fetchServerSupportRule() }
        a.await()
        b.await()

        coVerify(exactly = 1) { remoteConfig.fetchAndActivate() }
    }

    private companion object {
        val ASSETS = mapOf(
            "config_server_support_v2.json" to """{"rules":[]}""",
            "config_app_update_v2.json" to "{}",
            "config_feature_support.json" to """[{"feature":{"enabled":true}}]""",
        )
    }
}
