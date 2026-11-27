package app.ledger.packages.example.tests

import app.ledger.packages.example.greeting
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleTest {
    @Test fun trimsInputThroughPublicEntryPoint() {
        assertEquals("你好，小明", greeting(" 小明 "))
    }
    @Test fun providesDefaultNameThroughPublicEntryPoint() {
        assertEquals("你好，朋友", greeting("  "))
    }
}
