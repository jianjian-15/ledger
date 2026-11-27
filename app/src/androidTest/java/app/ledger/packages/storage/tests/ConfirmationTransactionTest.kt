package app.ledger.packages.storage.tests

import app.ledger.packages.storage.StorageTestHarness
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.TransactionRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.processing.ProcessingServices
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.Wallet
import app.ledger.packages.model.ClassificationRule
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** All tests create fresh in-memory Room databases, never the user's ledger. */
@RunWith(AndroidJUnit4::class)
class ConfirmationTransactionTest {
    private lateinit var harness: StorageTestHarness
    private lateinit var pending: PendingTransactionRepository
    private lateinit var transactions: TransactionRepository
    private lateinit var wallets: WalletRepository
    private lateinit var service: PendingTransactionProcessingService

    @Before fun setup() = runBlocking {
        harness = StorageTestHarness(ApplicationProvider.getApplicationContext<Context>())
        pending = harness.repositories.pending
        transactions = harness.repositories.transactions
        wallets = harness.repositories.wallets
        val categories = harness.repositories.categories
        categories.insert(Category("expense", "餐饮", CategoryType.EXPENSE, null, "", "#000000"))
        categories.insert(Category("income", "收入", CategoryType.INCOME, null, "", "#000000"))
        wallets.insert(Wallet("wallet", "现金", Wallet.WalletType.CASH, "", "#000000", balance = 100.0, initialBalance = 100.0))
        service = ProcessingServices.pending(harness.repositories.rules, pending, categories, wallets)
    }
    @After fun close() { harness.close() }

    private fun item(id: String = "pending", raw: String = "支付成功\n-12.34\n订单号\n12345") = PendingTransaction(
        id, raw, "12.34", 1795564800000, "餐饮", "expense", "wallet", 0.8f
    )
    private fun entry(id: String, source: PendingTransaction) = Transaction(
        id, 12.34, Transaction.TxType.EXPENSE, "expense", "wallet", "餐饮", source.extractedDate,
        source.rawData, 0.8f, true, true
    )

    @Test fun confirmPersistsFormalThenRemovesPendingAndChangesBalanceOnce() = runBlocking {
        val p = item(); pending.insert(p)
        assertTrue(service.convertToTransaction(p.id, "expense", "wallet"))
        assertNull(pending.getPendingTransactionById(p.id))
        assertEquals(1L, transactions.countTransactions())
        assertEquals(87.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
        assertFalse(service.convertToTransaction(p.id, "expense", "wallet"))
        assertEquals(1L, transactions.countTransactions())
        assertEquals(87.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }

    @Test fun concurrentConfirmCreatesOnlyOneFormalEntry() = runBlocking {
        val p = item(); pending.insert(p)
        val results = coroutineScope {
            (1..2).map { index -> async(Dispatchers.IO) {
                harness.repositories.pending.confirmPendingTransaction(p.id, entry("entry-$index", p))
            } }.awaitAll()
        }
        assertEquals(1, results.count { it })
        assertEquals(1L, transactions.countTransactions())
        assertEquals(87.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }

    @Test fun insertFailureKeepsPendingAndDoesNotOverwriteExistingEntry() = runBlocking {
        val existing = item("existing", "existing source")
        transactions.insert(entry("collision", existing))
        val p = item(); pending.insert(p)
        try { pending.confirmPendingTransaction(p.id, entry("collision", p)); fail("must abort") }
        catch (_: Exception) { }
        assertNotNull(pending.getPendingTransactionById(p.id))
        assertEquals("existing source", transactions.getTransactionById("collision")!!.rawSource)
        assertEquals(1L, transactions.countTransactions())
        assertEquals(87.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }

    @Test fun deletionFailureRollsBackFormalInsertAndWalletUpdate() = runBlocking {
        val p = item(); pending.insert(p)
        harness.rejectPendingDeletion()
        try { pending.confirmPendingTransaction(p.id, entry("entry", p)); fail("must rollback") }
        catch (_: Exception) { }
        assertNotNull(pending.getPendingTransactionById(p.id))
        assertEquals(0L, transactions.countTransactions())
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
    }

    @Test fun captureIsPersistentIdempotentBeforeAndAfterConfirmation() = runBlocking {
        val raw = "支付成功\n支付金额\n12.34元\n订单号\n12345"
        val first = service.capturePendingTransaction(raw)
        val restarted = harness.repositories.pending
        assertEquals(first.id, restarted.captureIfAbsent(first.copy(id = "new-id")).id)
        assertEquals(1L, restarted.countPendingTransactions())
        assertTrue(service.convertToTransaction(first.id, "expense", "wallet"))
        try { service.capturePendingTransaction(raw); fail("confirmed source must not recapture") }
        catch (_: IllegalArgumentException) { }
        assertEquals(0L, pending.countPendingTransactions())
    }

    @Test fun formalCrudKeepsBothWalletBalancesConsistent() = runBlocking {
        wallets.insert(Wallet("other", "银行卡", Wallet.WalletType.BANK_ACCOUNT, "", "#000000", balance = 50.0, initialBalance = 50.0))
        val original = entry("entry", item())
        transactions.insert(original)
        transactions.update(original.copy(walletId = "other", amount = 20.0))
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
        assertEquals(30.0, wallets.getWalletById("other")!!.balance, 0.0)
        transactions.deleteById("entry")
        assertEquals(50.0, wallets.getWalletById("other")!!.balance, 0.0)
    }

    @Test fun staleWalletMetadataDoesNotEraseNewTransactionBalance() = runBlocking {
        val stale = wallets.getWalletById("wallet")!!
        transactions.insert(entry("entry", item()))
        wallets.update(stale.copy(name = "renamed"))
        assertEquals(87.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
        wallets.update(wallets.getWalletById("wallet")!!.copy(initialBalance = 110.0))
        assertEquals(97.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }

    @Test fun classificationUsesRealTargetAndDoesNotOverwriteHigherPriorityRule() = runBlocking {
        val rules = harness.repositories.rules
        rules.insert(ClassificationRule("high", "餐饮", ClassificationRule.RulePattern.CONTAINS, "expense", "wallet", priority = 1, description = "high"))
        rules.insert(ClassificationRule("low", "餐饮", ClassificationRule.RulePattern.EXACT, "expense", "wallet", priority = 10, description = "low"))
        val classifier = ProcessingServices.classifier(
            rules, pending, harness.repositories.categories, wallets
        )
        val result = classifier.classify(item())
        assertEquals("high", result.matchedRuleId)
        assertEquals("expense", result.suggestedCategoryId)
        assertEquals(listOf("wallet"), result.suggestedWalletIds)
    }

    @Test fun manualAndAutomaticShareLedgerAndEditingPreservesSourceAndDate() = runBlocking {
        val auto = item(); pending.insert(auto)
        assertTrue(service.convertToTransaction(auto.id, "expense", "wallet"))
        val manual = entry("manual", item()).copy(amount = 20.0, type = Transaction.TxType.INCOME,
            categoryId = "income", rawSource = "manual", isAutoClassified = false, confidenceScore = 1f)
        transactions.insert(manual)
        transactions.update(manual.copy(description = "修改备注"))
        val saved = transactions.getTransactionById("manual")!!
        assertEquals(manual.timestamp, saved.timestamp)
        assertEquals(manual.rawSource, saved.rawSource)
        assertFalse(saved.isAutoClassified)
        assertEquals(2L, transactions.countTransactions())
        assertEquals(107.66, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }

    @Test fun stalePromptSnapshotCannotConfirmChangedBill() = runBlocking {
        val shown = item(); pending.insert(shown)
        pending.update(shown.copy(extractedAmount = "20.00"))
        try {
            service.confirmPendingTransaction(shown.id, "expense", "wallet", expected = shown)
            fail("stale prompt must not confirm a changed amount")
        } catch (_: IllegalArgumentException) { }
        assertNotNull(pending.getPendingTransactionById(shown.id))
        assertEquals(0L, transactions.countTransactions())
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
    }

    @Test fun transactionBoundaryRejectsChangedSnapshot() = runBlocking {
        val shown = item(); pending.insert(shown)
        pending.update(shown.copy(extractedDate = shown.extractedDate + 1000))
        try {
            pending.confirmPendingTransaction(shown.id, entry("stale", shown), shown)
            fail("transaction must compare user-confirmed snapshot")
        } catch (_: IllegalArgumentException) { }
        assertNotNull(pending.getPendingTransactionById(shown.id))
        assertEquals(0L, transactions.countTransactions())
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
    }

    @Test fun rejectionPersistsAndDoesNotChangeBalance() = runBlocking {
        val raw = "支付成功\n支付金额\n12.34元\n订单号\n12345"
        val bill = service.capturePendingTransaction(raw)
        service.rejectPendingTransaction(bill.id)
        assertNull(pending.getPendingTransactionById(bill.id))
        assertEquals(0L, transactions.countTransactions())
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
        try { service.capturePendingTransaction(raw); fail("ignored source must not recapture") }
        catch (_: IllegalArgumentException) { }
        assertEquals(0L, pending.countPendingTransactions())
    }

    @Test fun rejectFailureRollsBackFingerprintAndKeepsPending() = runBlocking {
        val bill = item(); pending.insert(bill)
        harness.rejectPendingDeletion()
        try { service.rejectPendingTransaction(bill.id); fail("must rollback") }
        catch (_: Exception) { }
        assertNotNull(pending.getPendingTransactionById(bill.id))
        assertEquals(bill.id, pending.captureIfAbsent(bill.copy(id = "retry")).id)
        assertEquals(100.0, wallets.getWalletById("wallet")!!.balance, 0.0)
    }

    @Test fun incomeIsNotSilentlyBookedAsExpense() = runBlocking {
        val p = item(raw = "收款成功\n收入金额\n12.34元")
        pending.insert(p)
        try { service.convertToTransaction(p.id, "expense", "wallet"); fail("wrong type") }
        catch (_: IllegalArgumentException) { }
        assertNotNull(pending.getPendingTransactionById(p.id))
        assertTrue(service.convertToTransaction(p.id, "income", "wallet"))
        assertEquals(Transaction.TxType.INCOME, transactions.getAllTransactions().first().single().type)
        assertEquals(112.34, wallets.getWalletById("wallet")!!.balance, 0.000001)
    }
}
