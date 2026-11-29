package com.bdcoder.sathi.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Optional app lock. Only a salted hash of the PIN is kept, never the PIN itself.
 * Reminders and the alarm page always work without the PIN (a locked app must never hide a dose).
 */
object Pin {
    fun hash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        return salt + ":" + digest(salt, pin)
    }

    fun matches(stored: String, pin: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2) return false
        return MessageDigest.isEqual(digest(parts[0], pin).toByteArray(), parts[1].toByteArray())
    }

    /** 4 to 8 digits, Bangla or English */
    fun clean(input: String): String =
        input.map { c -> val i = "০১২৩৪৫৬৭৮৯".indexOf(c); if (i >= 0) '0' + i else c }.filter { it.isDigit() }.joinToString("").take(8)

    private fun digest(salt: String, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        // many rounds so a stolen hash is slow to guess
        var bytes = (salt + pin).toByteArray()
        repeat(20_000) { bytes = md.digest(bytes) }
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
