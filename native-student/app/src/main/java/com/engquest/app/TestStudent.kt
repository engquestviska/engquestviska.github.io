package com.engquest.app

/**
 * A made-up student the test app can enter as with one tap. Each kind of build has its own `TestCopy`:
 * src/trial answers everything from inside the phone, src/debug and src/release have none.
 */
data class TestStudent(val label: String, val about: String, val username: String, val password: String)
