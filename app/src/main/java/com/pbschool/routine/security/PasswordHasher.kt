package com.pbschool.routine.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic PBKDF2-HMAC-SHA256 password hashing utility.
 * Never stores or compares plaintext passwords.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return Base64.getEncoder().encodeToString(salt)
    }

    fun hashPassword(password: CharArray, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            val hash = factory.generateSecret(spec).encoded
            Base64.getEncoder().encodeToString(hash)
        } finally {
            spec.clearPassword()
        }
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val chars = password.toCharArray()
        return try {
            hashPassword(chars, saltBase64)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val candidate = hashPassword(password, saltBase64)
        val a = Base64.getDecoder().decode(candidate)
        val b = Base64.getDecoder().decode(expectedHashBase64)
        return MessageDigest.isEqual(a, b)
    }
}
