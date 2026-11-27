package app.ledger.packages.example.lib

internal fun normalizedName(name: String): String = name.trim().ifBlank { "朋友" }
