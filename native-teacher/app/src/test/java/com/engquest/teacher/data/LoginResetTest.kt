package com.engquest.teacher.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LoginResetTest {
    private val server = MockWebServer()
    private lateinit var reset: LoginReset

    @Before fun setUp() { server.start(); reset = LoginReset(Api(server.url("/exec").toString(), OkHttpClient())) { Creds("teacher", "pw") } }
    @After fun tearDown() = server.shutdown()

    @Test fun `the new password comes back with the student's name`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"success":true,"studentNo":7,"name":"Raka Contoh","username":"XE2-07","password":"made-up"}"""))
        assertEquals(NewLogin("Raka Contoh", "XE2-07", "made-up"), reset.reset("XE2", "7"))
        val request = server.takeRequest()
        assertEquals("resetStudentPassword", request.requestUrl!!.queryParameter("action"))
        assertTrue(request.body.readUtf8().contains("\"studentNo\":\"7\""))
    }

    @Test fun `problems come back in plain words`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"error":"Student not found"}"""))
        assertEquals("No student with that number in this class.", reset.reset("XE2", "99").problem)
        server.enqueue(MockResponse().setBody("""{"error":"No account yet"}"""))
        assertTrue(reset.reset("XE2", "7").problem!!.startsWith("This student has no login yet"))
    }

    @Test fun `a wrong number or no login sends nothing`() = runBlocking {
        assertEquals("Type the student's number.", reset.reset("XE2", "abc").problem)
        assertEquals("Please log in again.", LoginReset(Api(server.url("/exec").toString(), OkHttpClient())) { null }.reset("XE2", "7").problem)
        assertEquals(0, server.requestCount)
    }
}
