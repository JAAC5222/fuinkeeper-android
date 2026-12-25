package com.example.finance.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.finance.data.local.dao.*
import com.example.finance.data.local.entity.*

@Database(
    entities = [
        WalletEntity::class, CategoryEntity::class, TransactionEntity::class, BudgetEntity::class,
        PendingMovementEntity::class, BankLinkEntity::class, MerchantCategoryEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun pendingMovementDao(): PendingMovementDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Wallets
                db.execSQL("ALTER TABLE wallets ADD COLUMN remoteId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE wallets ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE wallets ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                // Categories
                db.execSQL("ALTER TABLE categories ADD COLUMN remoteId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE categories ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE categories ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                // Transactions
                db.execSQL("ALTER TABLE transactions ADD COLUMN remoteId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                // Budgets
                db.execSQL("ALTER TABLE budgets ADD COLUMN remoteId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE budgets ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE budgets ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN sharedRemoteId TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS pending_movements (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, bank TEXT NOT NULL, kind TEXT NOT NULL, " +
                        "amount REAL NOT NULL, merchant TEXT, last4 TEXT, sourceText TEXT NOT NULL, " +
                        "postedAt INTEGER NOT NULL, fingerprint TEXT NOT NULL, status TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_movements_status ON pending_movements (status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_movements_fingerprint ON pending_movements (fingerprint)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS bank_links (bank TEXT NOT NULL, last4 TEXT NOT NULL, " +
                        "walletId INTEGER NOT NULL, PRIMARY KEY (bank, last4))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS merchant_categories (merchantKey TEXT NOT NULL, " +
                        "income INTEGER NOT NULL, categoryId INTEGER NOT NULL, PRIMARY KEY (merchantKey, income))"
                )
            }
        }
    }
}
