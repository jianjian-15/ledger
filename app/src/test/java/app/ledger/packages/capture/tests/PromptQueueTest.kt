package app.ledger.packages.capture.tests

import app.ledger.packages.capture.PromptQueue
import app.ledger.packages.model.BillFingerprint
import org.junit.Assert.*
import org.junit.Test

class PromptQueueTest {
    @Test fun fifoAndDuplicates() {
        val q = PromptQueue()
        assertTrue(q.offer("first")); assertFalse(q.offer("first")); assertTrue(q.offer("second"))
        assertEquals("first",q.peek()); q.remove("first"); assertEquals("second",q.peek())
    }
    @Test fun boundedWithoutDroppingCurrent() {
        val q = PromptQueue(1)
        assertTrue(q.offer("first")); assertFalse(q.offer("second")); assertEquals("first",q.peek())
    }
    @Test fun closingClearsQueueWithoutAction() {
        val q = PromptQueue(); q.offer("a"); q.offer("b"); q.clear(); assertNull(q.peek())
    }
    @Test fun blankIdsNotQueued() { assertFalse(PromptQueue().offer(" ")) }
    @Test fun fingerprintNormalizesOnlyWhitespace() {
        assertEquals(BillFingerprint.of("支付成功\n金额 12.00\n订单号 111"),BillFingerprint.of(" 支付成功 \n\n 金额 12.00 \n订单号 111\n"))
        assertNotEquals(BillFingerprint.of("支付成功\n金额 12.00\n订单号 111"),BillFingerprint.of("支付成功\n金额 12.00\n订单号 112"))
    }
    @Test fun fingerprintDoesNotStoreRawText() {
        val hash = BillFingerprint.of("私密商户 账单 12.34")
        assertEquals(64,hash.length); assertTrue(hash.matches(Regex("[0-9a-f]{64}")))
    }
}
