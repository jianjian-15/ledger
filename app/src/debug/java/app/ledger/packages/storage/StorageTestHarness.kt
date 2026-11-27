package app.ledger.packages.storage

import android.content.Context
import androidx.room.Room
import app.ledger.packages.storage.lib.AutoBookingDatabase

/** Test-only public seam. No production database and no private implementation in tests. */
class StorageTestHarness(context: Context) : AutoCloseable {
    private val database = Room.inMemoryDatabaseBuilder(
        context.applicationContext, AutoBookingDatabase::class.java
    ).build()
    val repositories: StorageRepositories = createRepositories(database)

    fun rejectPendingDeletion() {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_pending_delete BEFORE DELETE ON pending_transactions BEGIN SELECT RAISE(ABORT, 'test rollback'); END"
        )
    }
    override fun close() { database.close() }

    companion object {
        fun migrationDatabaseClass(): Class<out androidx.room.RoomDatabase> = AutoBookingDatabase::class.java
        fun pendingPromptMigration(): androidx.room.migration.Migration = AutoBookingDatabase.MIGRATION_1_2
    }
}
