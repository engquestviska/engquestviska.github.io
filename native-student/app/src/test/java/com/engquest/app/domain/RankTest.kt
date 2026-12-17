package com.engquest.app.domain

import com.engquest.app.ui.chronicle.tokenScript
import com.engquest.app.ui.login.newPasswordProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankTest {
    private fun xp(no: Int, total: Int) = Activeness(no, "S$no", 0, 0, 0, 0, 0, 0, 0, emptyList(), total, "")

    @Test fun serverRankWins() {
        val list = ActivenessList(listOf(xp(1, 10)), RankInfo(4, 30, 36))
        assertEquals(RankInfo(4, 30, 36), Rank.xp(list, 1))
        assertEquals("#4 of 30", Rank.xp(list, 1)!!.label())
    }

    @Test fun oldServerRankIsCountedFromTheWholeClassWithTiesSharing() {
        val list = ActivenessList(listOf(xp(1, 50), xp(2, 30), xp(3, 30), xp(4, 10)), null)
        assertEquals("#2 of 4", Rank.xp(list, 2)!!.label())
        assertEquals("#2 of 4", Rank.xp(list, 3)!!.label())
        assertEquals("#4 of 4", Rank.xp(list, 4)!!.label())
        assertNull(Rank.xp(list, 99))
    }

    @Test fun finalAndChapterFallbacksIgnoreStudentsWithoutAScore() {
        val rows = listOf(
            FinalRow(1, emptyMap(), mapOf("Final Score" to "40")),
            FinalRow(2, emptyMap(), mapOf("Final Score" to "")),
            FinalRow(3, emptyMap(), mapOf("Final Score" to "30")),
        )
        val f = FinalScores(emptyList(), emptyList(), rows)
        assertEquals("#2 of 2", Rank.finalScore(f, 3)!!.label())
        assertNull(Rank.finalScore(f, 2)!!.rank) // no score: not ranked
        val ch = ChapterScores(emptyList(), listOf(ChapterRow(1, emptyMap(), 80.0, null, ""), ChapterRow(2, emptyMap(), null, null, "")))
        assertEquals("#1 of 1", Rank.chapter(ch, 1)!!.label())
    }

    @Test fun notRankedHasNoLabel() {
        assertNull(RankInfo(null, 30, 36).label())
    }

    @Test fun newPasswordRules() {
        assertEquals("Use at least 6 letters or numbers.", newPasswordProblem("start1", "abc", "abc"))
        assertEquals("The two passwords are not the same.", newPasswordProblem("start1", "abcdef", "abcdeg"))
        assertEquals("Choose a password that is different from the old one.", newPasswordProblem("start1", "start1", "start1"))
        assertNull(newPasswordProblem("start1", "abcdef", "abcdef"))
    }

    @Test fun chronicleTokenScriptQuotesTheTokenOrRemovesIt() {
        assertTrue(tokenScript("a\"b").contains("setItem('eq_student_token',\"a\\\"b\")"))
        assertTrue(tokenScript(null).contains("removeItem('eq_student_token')"))
    }
}
