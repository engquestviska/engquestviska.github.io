package com.engquest.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.KeyStore

/**
 * The student's login token (from `studentLogin`). On the phone it lives in encrypted prefs; if
 * those cannot be opened it is kept in memory only (the student logs in again), never a crash.
 * [state] changes when the token is saved, cleared or ended by the server, so the app can show the login.
 */
class TokenStore(private val prefs: SharedPreferences?) {
    private val _state = MutableStateFlow(prefs?.getString(TOKEN, null)?.takeIf { it.isNotBlank() })
    val state: StateFlow<String?> = _state

    private val _expired = MutableStateFlow(false)

    /** True after the server said "log in again" (token ended), until the next login or log out. */
    val expired: StateFlow<Boolean> = _expired

    fun get(): String? = _state.value

    fun save(token: String) {
        prefs?.edit()?.putString(TOKEN, token)?.apply()
        _expired.value = false
        _state.value = token
    }

    /** Log out: forget the token. */
    fun clear() {
        prefs?.edit()?.remove(TOKEN)?.apply()
        _expired.value = false
        _state.value = null
    }

    /** The server refused the token (`needLogin`): forget it and remember why. */
    fun expire() {
        if (_state.value == null) return
        prefs?.edit()?.remove(TOKEN)?.apply()
        _expired.value = true
        _state.value = null
    }

    companion object {
        private const val TOKEN = "studentToken"
        private const val FILE = "student-secure"

        /** The app's real store: encrypted with a key from the Android Keystore; reset once if damaged. */
        fun open(context: Context): TokenStore {
            val prefs = try {
                secure(context)
            } catch (e: Exception) {
                runCatching {
                    context.deleteSharedPreferences(FILE)
                    KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                }
                try { secure(context) } catch (e2: Exception) { null }
            }
            return TokenStore(prefs)
        }

        private fun secure(context: Context): SharedPreferences = EncryptedSharedPreferences.create(
            context,
            FILE,
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }
}
