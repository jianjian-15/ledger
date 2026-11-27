package app.ledger.packages.example

import app.ledger.packages.example.lib.normalizedName

/** Copy/delete this starter package; production code does not depend on it. */
fun greeting(name: String): String = "你好，${normalizedName(name)}"
