package com.example.finance.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.finance.data.local.dao.*
import com.example.finance.data.local.entity.*

@Database(
    entities = [WalletEntity::class, CategoryEntity::class, TransactionEntity::class, BudgetEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao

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
    }
}
