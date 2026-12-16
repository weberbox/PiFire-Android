package com.weberbox.pifire.core.data.crypto

import android.content.Context
import com.weberbox.pifire.core.constants.AppConfig
import com.weberbox.pifire.core.data.pref.Pref
import com.weberbox.pifire.core.data.pref.Prefs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LostKeyCleanupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val prefs: Prefs = mockk(relaxed = true)
    private lateinit var context: Context
    private lateinit var cleanup: LostKeyCleanup

    @Before
    fun setUp() {
        context = mockk {
            every { applicationContext } returns this
            every { filesDir } returns tempFolder.root
        }
        every { prefs.contains(any()) } returns false
        mockkObject(Crypto)
        every { Crypto.ensureKey() } just runs
        cleanup = LostKeyCleanup(appContext = context, prefs = prefs)
    }

    @After
    fun tearDown() {
        unmockkObject(Crypto)
    }

    @Test
    fun `restored data without a key is cleared and flagged`() {
        every { Crypto.hasKey() } returns false
        createDataFile(AppConfig.SETTINGS_DATA_NAME)
        val headers = createDataFile(AppConfig.HEADERS_DATA_NAME)
        val push = createDataFile(AppConfig.PUSH_REGISTRATION_DATA_NAME)
        every { prefs.contains(Pref.sentryUserEmail) } returns true

        cleanup.run()

        assertFalse(headers.exists())
        assertFalse(push.exists())
        Pref.encrypted.forEach { verify { prefs.clear(it) } }
        verify { prefs.set(pref = Pref.restoredLoginsLost, value = true) }
        verify { Crypto.ensureKey() }
    }

    @Test
    fun `restored settings alone are flagged`() {
        every { Crypto.hasKey() } returns false
        createDataFile(AppConfig.SETTINGS_DATA_NAME)

        cleanup.run()

        verify { prefs.set(pref = Pref.restoredLoginsLost, value = true) }
    }

    @Test
    fun `fresh install only creates the key`() {
        every { Crypto.hasKey() } returns false

        cleanup.run()

        verify(exactly = 0) { prefs.set(pref = Pref.restoredLoginsLost, value = any()) }
        verify { Crypto.ensureKey() }
    }

    @Test
    fun `existing key leaves data alone`() {
        every { Crypto.hasKey() } returns true
        val headers = createDataFile(AppConfig.HEADERS_DATA_NAME)

        cleanup.run()

        assertTrue(headers.exists())
        verify(exactly = 0) { prefs.clear(any<Pref<String>>()) }
        verify(exactly = 0) { Crypto.ensureKey() }
    }

    @Test
    fun `unreadable keystore leaves data alone`() {
        every { Crypto.hasKey() } returns null
        val headers = createDataFile(AppConfig.HEADERS_DATA_NAME)

        cleanup.run()

        assertTrue(headers.exists())
        verify(exactly = 0) { prefs.set(pref = Pref.restoredLoginsLost, value = any()) }
    }

    @Test
    fun `failing key creation does not throw`() {
        every { Crypto.hasKey() } returns false
        every { Crypto.ensureKey() } throws IllegalStateException("keystore")

        cleanup.run()
    }

    private fun createDataFile(name: String): File = File(tempFolder.root, "datastore/$name").apply {
        parentFile?.mkdirs()
        writeText("data")
    }
}
