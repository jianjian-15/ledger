package app.ledger.packages.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Keeps a local non-reversible fingerprint, not a second copy of the rejected bill. */
@Entity(tableName = "ignored_bills")
data class IgnoredBill(@PrimaryKey val fingerprint: String, val ignoredAt: Long)
