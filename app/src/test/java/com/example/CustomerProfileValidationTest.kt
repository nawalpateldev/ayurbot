package com.example

import com.example.data.model.UserProfile
import com.example.data.model.isValidPhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerProfileValidationTest {

    @Test
    fun `phone validator accepts 10 to 15 digits with formatting`() {
        assertTrue(isValidPhoneNumber("9876543210"))
        assertTrue(isValidPhoneNumber("+91 98765-43210"))
        assertTrue(isValidPhoneNumber("+1 (415) 555-0199"))
        assertFalse(isValidPhoneNumber(""))
        assertFalse(isValidPhoneNumber("98765"))
        assertFalse(isValidPhoneNumber("12345678901234567"))
    }

    @Test
    fun `complete customer profile requires name valid phone and address fields`() {
        val complete = UserProfile(
            firstName = "Aarav",
            lastName = "Sharma",
            phone = "+919876543210",
            address = "14 MG Road",
            city = "Bengaluru",
            state = "Karnataka",
            country = "India",
            pincode = "560038"
        )
        assertTrue(complete.hasCompleteCustomerDetails())
        assertEquals("14 MG Road, Bengaluru, Karnataka, India - 560038", complete.formattedAddress())

        assertFalse(complete.copy(phone = "12345").hasCompleteCustomerDetails())
        assertFalse(complete.copy(firstName = " ").hasCompleteCustomerDetails())
        assertFalse(complete.copy(pincode = "").hasCompleteCustomerDetails())
    }
}
