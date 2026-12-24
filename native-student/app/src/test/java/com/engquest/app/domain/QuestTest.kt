package com.engquest.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestTest {
    private fun parse(json: String) = Parse.quest(Json.parseToJsonElement(json).jsonObject)
    private val questions = listOf("a", "b", "c").map { QuestQuestion(it, listOf("right", "x", "y", "z")) }

    @Test fun readsTheFourKindsAndHidesWhatItCannotPlay() {
        val pairs = parse("""{"success":true,"quest":{"day":"2027-01-04","game":"pairs","points":10,"pairs":[["brave","berani"]],"done":true}}""")!!
        assertEquals(listOf("brave" to "berani"), pairs.pairs)
        assertTrue(pairs.done)
        assertEquals(listOf(listOf("I", "eat")), parse("""{"quest":{"day":"d","game":"sentences","points":10,"sentences":[{"id":"Aku makan.","en":["I eat"]}],"done":false}}""")!!.sentences[0].orders)
        assertEquals("yes", parse("""{"quest":{"day":"d","game":"boss","points":20,"lives":4,"questions":[{"q":"?","options":["yes","no"]}]}}""")!!.questions[0].right)
        assertNull(parse("""{"success":true}"""))
        assertNull(parse("""{"error":"Not allowed in batch: getDailyQuest"}"""))
        assertNull(parse("""{"quest":{"day":"d","game":"something new","points":10}}"""))
        assertNull(parse("""{"quest":{"day":"d","game":"battle","points":10,"lives":3,"questions":[]}}"""))
    }

    @Test fun aMissedQuestionComesBackAndLivesRunOut() {
        val start = Battle(questions, 2, 3)
        val missed = start.miss()
        assertEquals(listOf("b", "c", "a"), missed.queue.map { it.text })
        assertFalse(missed.lost)
        assertTrue(missed.miss().lost)
        assertTrue(missed.hit().hit().hit().won)
    }

    @Test fun aSentenceCanBeBuiltChangedAndHelped() {
        val s = QuestSentence("Aku melihat apa yang aku mau.", listOf("I see what I want".split(' ')))
        repeat(50) { seed ->
            var b = SentenceBuild.of(s, Random(seed))
            assertFalse(b.bank.map { it.text } in s.orders)
            // A wrong first word goes back; the help then builds the whole sentence.
            b = b.move(b.bank.first { it.text == "want" })
            repeat(5) { b = b.help(); assertEquals(5, b.bank.size + b.placed.size) }
            assertTrue(b.right)
            assertEquals(b, b.help())
            assertFalse(b.move(b.placed.first()).right)
        }
    }

    @Test fun eitherOrderOfASentenceIsRight() {
        val s = QuestSentence("Matikan lampunya.", listOf("Turn off the lights".split(' '), "Turn the lights off".split(' ')))
        var b = SentenceBuild.of(s)
        for (w in s.orders[1]) b = b.move(b.bank.first { it.text == w })
        assertTrue(b.right)
        var c = SentenceBuild.of(s)
        for (w in listOf("Turn", "the")) c = c.move(c.bank.first { it.text == w })
        assertEquals("Turn the lights", c.help().placed.joinToString(" ") { it.text })
        assertNotNull(c)
    }
}
