package com.example.data.repository

import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import java.net.URL

internal object EmailOtp {
    fun validAddress(email: String) =
        email.length <= 254 && email.matches(Regex("""[^\s@,;<>]+@[^\s@,;<>]+\.[^\s@,;<>]+"""))

    private fun endpoint(action: String) = FirebaseFunctions.getInstance()
        .getHttpsCallableFromUrl(URL("https://auth.med-z.store/$action"))

    suspend fun send(email: String): String {
        val result = endpoint("sendEmailOtp")
            .call(mapOf("email" to email)).await()
        return result.data as String
    }

    suspend fun verify(email: String, challenge: String, code: String): AuthCredential {
        val result = endpoint("verifyEmailOtp")
            .call(mapOf("email" to email, "challenge" to challenge, "code" to code)).await()
        return EmailAuthProvider.getCredentialWithLink(email, result.data as String)
    }
}
