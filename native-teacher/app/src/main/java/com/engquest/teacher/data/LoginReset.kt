package com.engquest.teacher.data

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A new starter password (the server shows it this one time only), or [problem] in plain words. */
data class NewLogin(val name: String = "", val username: String = "", val password: String = "", val problem: String? = null)

/**
 * Makes a new starter password for a student who forgot theirs. Online only (no outbox): the
 * password must be on screen straight away, and it is never stored on this phone.
 */
class LoginReset(private val api: Api, private val creds: () -> Creds?) {
    suspend fun reset(className: String, studentNo: String): NewLogin {
        val no = studentNo.trim()
        if (no.toIntOrNull() == null) return NewLogin(problem = "Type the student's number.")
        val login = creds() ?: return NewLogin(problem = "Please log in again.")
        return try {
            val r = api.write(
                "resetStudentPassword",
                mapOf("className" to className, "studentNo" to no, "username" to login.username, "password" to login.password),
            )
            fun text(key: String) = (r[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (text("password").isEmpty()) NewLogin(problem = "Couldn't make a new password. Please try again.")
            else NewLogin(text("name"), text("username"), text("password"))
        } catch (e: ApiError) {
            NewLogin(
                problem = when (e.message) {
                    "Student not found" -> "No student with that number in this class."
                    "No account yet" -> "This student has no login yet. Make the class logins on the website, under Students."
                    else -> e.userMessage
                },
            )
        }
    }
}
