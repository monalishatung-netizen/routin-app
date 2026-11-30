package com.pbschool.routine

import com.pbschool.routine.security.PasswordHasher
import org.junit.Assert.*
import org.junit.Test

class PasswordHasherTest {

    @Test
    fun `hashes and verifies password securely without plaintext`() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword("SchoolAdmin@2026", salt)

        assertNotEquals("SchoolAdmin@2026", hash)
        assertTrue(PasswordHasher.verifyPassword("SchoolAdmin@2026", salt, hash))
        assertFalse(PasswordHasher.verifyPassword("WrongPassword", salt, hash))
    }
}
