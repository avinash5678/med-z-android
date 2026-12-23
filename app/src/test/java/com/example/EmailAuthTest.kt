package com.example

import com.example.data.repository.EmailOtp
import com.example.ui.screens.auth.emailErrorMessage
import com.google.firebase.functions.FirebaseFunctionsException.Code
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmailAuthTest {
    @Test
    fun distinguishesAppVerificationFromServiceFailure() {
        assertTrue(emailErrorMessage(Code.UNAUTHENTICATED).contains("App verification failed"))
        assertTrue(emailErrorMessage(Code.UNAVAILABLE).contains("unavailable"))
    }

    @Test
    fun acceptsEmailAddressesWithoutTreatingPhoneNumbersAsEmails() {
        assertTrue(EmailOtp.validAddress("name+tag@example.org"))
        for (invalid in listOf("", "9876543210", "a@b", "a b@example.org", "a@@example.org")) {
            assertFalse(EmailOtp.validAddress(invalid))
        }
    }
}
