package com.engquest.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class OldLessonsTest {
    private fun json(s: String) = Json.parseToJsonElement(s) as JsonObject

    @Test
    fun `last semester's files are read per chapter, with their chapter names`() {
        val old = Parse.oldLessons(json("""{"success":true,"count":3,"names":["Report","Narrative","News"],
            "chapters":[[{"title":"Report slides","link":"x"}],[],[{"title":"News task","link":"y"}]],"reading":[{"title":"Old Well"}],"video":[]}"""))
        assertEquals(listOf("Report", "Narrative", "News"), old.names)
        assertEquals(listOf("Report slides"), old.chapters[0].map { it.title })
        assertEquals(listOf("News task"), old.chapters[2].map { it.title })
        assertEquals(listOf("Old Well"), old.reading.map { it.title })
        assertEquals(3, old.count)
    }

    @Test
    fun `an answer from before the rollover has nothing old`() {
        assertEquals(0, Parse.oldLessons(json("""{"success":true}""")).count)
    }
}
