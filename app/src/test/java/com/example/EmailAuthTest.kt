package com.example

import com.example.data.repository.EmailOtp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailAuthTest {
    @Test
    fun acceptsEmailAddressesWithoutTreatingPhoneNumbersAsEmails() {
        assertTrue(EmailOtp.validAddress("name+tag@example.org"))
        for (invalid in listOf("", "9876543210", "a@b", "a b@example.org", "a@@example.org")) {
            assertFalse(EmailOtp.validAddress(invalid))
        }
    }
}
