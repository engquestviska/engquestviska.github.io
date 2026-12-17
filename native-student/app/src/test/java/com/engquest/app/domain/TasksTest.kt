package com.engquest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same cases as the website's scripts/student-logic.test.mjs. */
class TasksTest {
    private fun file(title: String, type: String = "pdf", link: String = "https://drive.google.com/file/d/x/view") = Material(title, link, type, "")
    private fun chapters(files: List<List<Material>> = emptyList(), statuses: Map<String, String> = emptyMap(), items: List<MySubmission> = emptyList(), ticks: Map<String, Boolean> = emptyMap(), marks: List<ChapterRow?> = emptyList(), queued: Set<String> = emptySet()) =
        buildChapters(emptyList(), MySubmissions(statuses, items), ticks, files, marks, queued)

    @Test fun sentBackWorkComesBeforeNewWork() {
        val c = chapters(listOf(listOf(file("a"), file("b")), listOf(file("c"))), mapOf("C1T1" to "approved", "C2T1" to "rejected"))
        assertEquals("C2T1", nextTask(c)!!.key)
        assertEquals(2, currentChapter(c))
    }

    @Test fun aTaskWithoutInstructionsIsNeverPushedAsNext() {
        val c = chapters(listOf(listOf(file("a"))))
        assertEquals("C1T1", nextTask(c)!!.key)
        assertEquals(0 to 1, taskCounts(c))
        assertNull(nextTask(chapters()))
        assertEquals(1, currentChapter(chapters()))
    }

    @Test fun workOnPaperCountsAsDoneAndAZeroDoesNot() {
        val c = chapters(ticks = mapOf("C1T1" to true), marks = listOf(ChapterRow(1, mapOf("Task 1" to 0.0, "Task 2" to 80.0, "Task 3" to 0.0), null, null, "")))
        assertEquals(listOf(TaskState.DONE, TaskState.DONE, TaskState.TODO), c[0].tasks.map { it.state })
        assertEquals(listOf(null, 80.0, null), c[0].tasks.map { it.score })
    }

    @Test fun oneJudgedPhotoDecidesTheTask() {
        fun state(a: String, b: String) = chapters(statuses = mapOf("C1T1" to b), items = listOf(MySubmission(1, "C1T1", a, "", ""), MySubmission(2, "C1T1", b, "", "")))[0].tasks[0].state
        assertEquals(TaskState.DONE, state("approved", "pending"))
        assertEquals(TaskState.BACK, state("rejected", "approved"))
        assertEquals(TaskState.WAIT, state("pending", "pending"))
    }

    @Test fun photosStillOnThePhoneShowAsSending() {
        val c = chapters(listOf(listOf(file("a"), file("b"))), queued = setOf("C1T1"))
        assertEquals(TaskState.SENDING, c[0].tasks[0].state)
        assertEquals("C1T2", nextTask(c)!!.key)
        assertEquals(1 to 2, taskCounts(c))
    }

    @Test fun filesGoToTheTaskTheirTitleNames() {
        val (slots, extra) = placeFiles(listOf(file("Grammar Exercise"), file("Task 1"), file("Task 3 Past Simple"), file("Word list")))
        assertEquals(listOf("Instructions", "Grammar Exercise", "Past Simple"), slots.map { it?.title })
        assertEquals(listOf("Word list"), extra.map { it.title })
    }

    @Test fun datesNamesAndNumbersReadNaturally() {
        val now = 1799784000000L // 2027-01-12 20:00 UTC, already 13 January in Jakarta
        assertEquals("Today", niceDate("2027-01-13 01:00", now))
        assertEquals("Yesterday", niceDate("2027-01-12", now))
        assertEquals("Mon, 4 Jan", niceDate("2027-01-04", now))
        assertEquals("", niceDate("", now))
        assertEquals("XI F-7", classLabel("XIF7"))
        assertEquals("X E-1", classLabel("XE1"))
        assertEquals("Raka", firstName("RAKA CONTOH"))
        assertEquals("85.5", plain(85.5))
        assertEquals("90", plain(90.0))
    }

    @Test fun linksOpenTheRightPlace() {
        assertEquals("https://www.youtube.com/watch?v=abcdef12345", openLink(file("v", "yt", "https://drive.google.com/file/d/abcdef12345/view")))
        assertEquals("https://www.youtube.com/watch?v=abcdef12345", openLink(file("v", "file", "https://youtu.be/abcdef12345")))
        assertEquals("https://drive.google.com/file/d/x/view", openLink(file("d")))
        assertNull(openLink(file("bad", "file", "javascript:alert(1)")))
    }
}
