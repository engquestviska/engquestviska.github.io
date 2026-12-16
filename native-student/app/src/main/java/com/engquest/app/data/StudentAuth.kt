package com.engquest.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Who the server says logged in. */
data class StudentInfo(val className: String, val studentNo: Int, val name: String, val nickname: String)

sealed interface AuthResult {
    data class LoggedIn(val token: String, val mustChange: Boolean, val student: StudentInfo) : AuthResult
    /** New password saved; the reply has a fresh token but no student details. */
    data class PasswordChanged(val token: String) : AuthResult
    data class WrongPassword(val triesLeft: Int?) : AuthResult
    data class Locked(val retryAt: Long) : AuthResult
    /** The server answered with some other refusal (e.g. "New password must be 6-64 characters"). */
    data class Refused(val message: String) : AuthResult
    data object NoNetwork : AuthResult
    data class Busy(val message: String) : AuthResult
}

const val NO_NETWORK_MESSAGE =
    "Cannot reach the server. Check your internet. On XL, turn on Private DNS and set it to one.one.one.one, then try again."

/** One friendly sentence for every way a login can fail (same words as the website). */
fun authMessage(r: AuthResult, now: Long): String = when (r) {
    is AuthResult.Locked -> {
        val minutes = maxOf(1L, (r.retryAt - now + 59_999) / 60_000)
        "Too many wrong tries. Try again in $minutes ${if (minutes == 1L) "minute" else "minutes"}, or ask your teacher."
    }
    is AuthResult.WrongPassword -> "Wrong username or password." + (r.triesLeft?.takeIf { it > 0 }?.let { " $it tries left." } ?: "")
    is AuthResult.Refused -> r.message
    is AuthResult.Busy -> r.message
    AuthResult.NoNetwork -> NO_NETWORK_MESSAGE
    is AuthResult.LoggedIn, is AuthResult.PasswordChanged -> ""
}

/** The student account calls: log in, and the forced new password. */
class StudentAuth(private val api: Api, private val clock: () -> Long = System::currentTimeMillis) {
    suspend fun login(username: String, password: String): AuthResult =
        call("studentLogin", mapOf("username" to username.trim(), "password" to password))

    /** Needs the password the student just typed (the starter one); gives a new token. */
    suspend fun changePassword(username: String, password: String, newPassword: String): AuthResult =
        call("studentChangePassword", mapOf("username" to username.trim(), "password" to password, "newPassword" to newPassword))

    fun message(r: AuthResult) = authMessage(r, clock())

    private suspend fun call(action: String, params: Map<String, String>): AuthResult {
        val j = try {
            api.writeRaw(action, params)
        } catch (e: ApiError.Offline) {
            return AuthResult.NoNetwork
        } catch (e: ApiError.RetryLater) {
            return AuthResult.Busy(e.userMessage)
        } catch (e: ApiError) {
            return AuthResult.Refused(e.userMessage)
        }
        return parseAuth(j)
    }

    internal fun parseAuth(j: JsonObject): AuthResult {
        val error = (j["error"] as? JsonPrimitive)?.contentOrNull
        if (error == "Locked") return AuthResult.Locked((j["retryAt"] as? JsonPrimitive)?.longOrNull ?: 0L)
        if (error == "Wrong username or password") {
            return AuthResult.WrongPassword((j["triesLeft"] as? JsonPrimitive)?.longOrNull?.toInt())
        }
        if (error != null) return AuthResult.Refused(error)
        val token = (j["token"] as? JsonPrimitive)?.contentOrNull
        if ((j["success"] as? JsonPrimitive)?.booleanOrNull != true || token.isNullOrBlank()) {
            return AuthResult.Refused("Something went wrong. Please try again.")
        }
        val s = j["student"] as? JsonObject ?: return AuthResult.PasswordChanged(token)
        fun str(k: String) = (s[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val info = StudentInfo(str("className"), str("studentNo").toDoubleOrNull()?.toInt() ?: 0, str("name"), str("nickname"))
        val must = (j["mustChange"] as? JsonPrimitive)?.booleanOrNull == true
        return AuthResult.LoggedIn(token, must, info)
    }
}
