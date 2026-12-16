package com.engquest.app.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TokenStoreTest {
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("token-store-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }

    @Test fun savedTokenSurvivesARestart() {
        TokenStore(prefs).save("abc")
        assertEquals("abc", TokenStore(prefs).get())
    }

    @Test fun logOutForgetsIt() {
        val s = TokenStore(prefs)
        s.save("abc")
        s.clear()
        assertNull(s.get())
        assertNull(TokenStore(prefs).get())
        assertFalse(s.expired.value)
    }

    @Test fun theServerEndingTheLoginForgetsItAndRemembersWhy() {
        val s = TokenStore(prefs)
        s.save("abc")
        s.expire()
        assertNull(s.get())
        assertNull(TokenStore(prefs).get())
        assertTrue(s.expired.value)
        s.save("def") // the next login resets the reason
        assertFalse(s.expired.value)
    }

    @Test fun withoutAStoreTheTokenLivesInMemoryOnly() {
        val s = TokenStore(null)
        s.save("abc")
        assertEquals("abc", s.get())
    }
}
