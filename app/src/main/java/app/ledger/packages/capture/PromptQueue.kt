package app.ledger.packages.capture

/** Bounded FIFO: overflow stays in Room pending; never silently confirms or rejects. */
class PromptQueue(private val capacity: Int = 10) {
    private val ids = linkedSetOf<String>()
    init { require(capacity > 0) }
    fun offer(id: String): Boolean = id.isNotBlank() && ids.size < capacity && ids.add(id)
    fun peek(): String? = ids.firstOrNull()
    fun remove(id: String) { ids.remove(id) }
    fun clear() { ids.clear() }
}
