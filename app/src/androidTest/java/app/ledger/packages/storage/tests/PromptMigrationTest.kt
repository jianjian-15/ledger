package app.ledger.packages.storage.tests

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.ledger.packages.storage.StorageTestHarness
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

/** This fixed test-only database is created by the test runner, never the live ledger. */
class PromptMigrationTest {
    @get:Rule val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), StorageTestHarness.migrationDatabaseClass(),
        emptyList(), FrameworkSQLiteOpenHelperFactory()
    )
    @Test fun versionOneBalanceAndPendingSurviveUpgrade() {
        val name = "prompt-migration-instrumentation-only"
        helper.createDatabase(name,1).apply {
            execSQL("INSERT INTO wallets (id,name,type,icon,color,balance,is_default,is_custom,sorting_order,initial_balance) VALUES ('synthetic-wallet','测试','CASH','','#000000',100,0,1,0,100)")
            execSQL("INSERT INTO pending_transactions (id,raw_data,extracted_amount,extracted_date,extracted_description,suggested_category_id,suggested_wallet_id,confidence_score,captured_time,is_starred,has_link) VALUES ('synthetic-pending','test source','12.34',1,'测试','','',0,1,0,0)")
            close()
        }
        helper.runMigrationsAndValidate(name,2,true,StorageTestHarness.pendingPromptMigration()).apply {
            query("SELECT balance FROM wallets WHERE id='synthetic-wallet'").use { assertTrue(it.moveToFirst()); assertEquals(100.0,it.getDouble(0),0.0) }
            query("SELECT extracted_amount FROM pending_transactions WHERE id='synthetic-pending'").use { assertTrue(it.moveToFirst()); assertEquals("12.34",it.getString(0)) }
            query("SELECT COUNT(*) FROM ignored_bills").use { assertTrue(it.moveToFirst()); assertEquals(0,it.getInt(0)) }
            close()
        }
    }
}
