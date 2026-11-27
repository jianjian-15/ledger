package app.ledger.packages.storage.lib

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.ledger.packages.model.IgnoredBill
import app.ledger.packages.storage.lib.dao.IgnoredBillDao
import app.ledger.packages.storage.lib.converters.Converters
import app.ledger.packages.storage.lib.dao.CategoryDao
import app.ledger.packages.storage.lib.dao.ClassificationRuleDao
import app.ledger.packages.storage.lib.dao.PendingTransactionDao
import app.ledger.packages.storage.lib.dao.TransactionDao
import app.ledger.packages.storage.lib.dao.WalletDao
import app.ledger.packages.model.Category
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Wallet

/**
 * Room 数据库 - 应用的数据访问层
 */
@Database(
    entities = [
        Transaction::class,
        Category::class,
        Wallet::class,
        PendingTransaction::class,
        ClassificationRule::class,
        IgnoredBill::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AutoBookingDatabase : RoomDatabase() {
    
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun walletDao(): WalletDao
    abstract fun pendingTransactionDao(): PendingTransactionDao
    abstract fun classificationRuleDao(): ClassificationRuleDao
    abstract fun ignoredBillDao(): IgnoredBillDao
    
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `ignored_bills` (`fingerprint` TEXT NOT NULL, `ignoredAt` INTEGER NOT NULL, PRIMARY KEY(`fingerprint`))")
            }
        }

        @Volatile
        private var INSTANCE: AutoBookingDatabase? = null
        
        fun getDatabase(context: Context): AutoBookingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also {
                    INSTANCE = it
                }
            }
        }
        
        private fun buildDatabase(context: Context): AutoBookingDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AutoBookingDatabase::class.java,
                "autobooking_database"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}