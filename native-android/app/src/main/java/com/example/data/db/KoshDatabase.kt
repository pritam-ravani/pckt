package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

object DefaultCategories {
    const val FOOD = "Food & Dining"
    const val GROCERIES = "Groceries"
    const val BILLS = "Bills & Utilities"
    const val SHOPPING = "Shopping"
    const val TRAVEL = "Travel & Fuel"
    const val HEALTH = "Health & Medicines"
    const val TRANSFERS = "Transfers"
    const val SUBSCRIPTIONS = "Subscriptions"
    const val INCOME = "Income & Refunds"
    const val OTHER = "Other"

    val list = listOf(
        CategoryEntity(id = 1, name = FOOD, iconKey = "restaurant", colorHex = 0xFFF97316, isDefault = true),
        CategoryEntity(id = 2, name = GROCERIES, iconKey = "shopping_basket", colorHex = 0xFF22C55E, isDefault = true),
        CategoryEntity(id = 3, name = BILLS, iconKey = "receipt_long", colorHex = 0xFF3B82F6, isDefault = true),
        CategoryEntity(id = 4, name = SHOPPING, iconKey = "shopping_bag", colorHex = 0xFFEC4899, isDefault = true),
        CategoryEntity(id = 5, name = TRAVEL, iconKey = "directions_car", colorHex = 0xFF06B6D4, isDefault = true),
        CategoryEntity(id = 6, name = HEALTH, iconKey = "local_hospital", colorHex = 0xFFEF4444, isDefault = true),
        CategoryEntity(id = 7, name = TRANSFERS, iconKey = "swap_horiz", colorHex = 0xFF8B5CF6, isDefault = true, isExpense = false),
        CategoryEntity(id = 8, name = SUBSCRIPTIONS, iconKey = "autorenew", colorHex = 0xFFF59E0B, isDefault = true),
        CategoryEntity(id = 9, name = INCOME, iconKey = "trending_up", colorHex = 0xFF10B981, isDefault = true, isExpense = false),
        CategoryEntity(id = 10, name = OTHER, iconKey = "category", colorHex = 0xFF64748B, isDefault = true)
    )
}

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class,
        BudgetEntity::class,
        DuplicateCandidateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KoshDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun budgetDao(): BudgetDao
    abstract fun duplicateCandidateDao(): DuplicateCandidateDao

    companion object {
        @Volatile
        private var INSTANCE: KoshDatabase? = null

        fun getInstance(context: Context): KoshDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KoshDatabase::class.java,
                    "kosh_finance.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
