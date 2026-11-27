package app.ledger.packages.model

import java.security.MessageDigest

/** Only whitespace normalization: never merge distinct purchases by amount/time alone. */
object BillFingerprint {
    fun of(raw: String): String {
        val canonical = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
