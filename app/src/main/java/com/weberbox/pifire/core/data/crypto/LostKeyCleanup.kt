package com.weberbox.pifire.core.data.crypto

import android.content.Context
import androidx.datastore.dataStoreFile
import com.weberbox.pifire.core.constants.AppConfig
import com.weberbox.pifire.core.data.pref.Pref
import com.weberbox.pifire.core.data.pref.Prefs
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Android backup and device transfer restore the app's files but never its keystore key, so
 * anything encrypted on the old device can't be read here. Runs at startup, before anything reads
 * encrypted data: when the key is missing but saved data exists, the data came from another
 * device. Its encrypted parts are dropped quietly (an expected loss, not an error), and the user
 * is told to re-enter their server logins. Once the key exists, a failed decrypt is a real error
 * and is still logged.
 */
class LostKeyCleanup @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val prefs: Prefs,
) {

    fun run() {
        // Null: the keystore can't be read, so leave the data alone rather than guess
        if (Crypto.hasKey() != false) return

        val encryptedFiles = ENCRYPTED_DATA_NAMES.map { appContext.dataStoreFile(it) }
        val restored = appContext.dataStoreFile(AppConfig.SETTINGS_DATA_NAME).exists() ||
            encryptedFiles.any { it.exists() } ||
            Pref.encrypted.any { prefs.contains(it) }

        if (restored) {
            encryptedFiles.forEach { it.delete() }
            Pref.encrypted.forEach { prefs.clear(it) }
            prefs.set(pref = Pref.restoredLoginsLost, value = true)
        }

        // Runs before logging is set up; a keystore that can't create keys fails again, logged,
        // on the first encrypt
        try {
            Crypto.ensureKey()
        } catch (_: Exception) {
        }
    }

    private companion object {
        val ENCRYPTED_DATA_NAMES = listOf(
            AppConfig.HEADERS_DATA_NAME,
            AppConfig.PUSH_REGISTRATION_DATA_NAME,
        )
    }
}
