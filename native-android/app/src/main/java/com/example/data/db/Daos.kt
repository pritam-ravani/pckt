package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isExcludedDuplicate = 0 ORDER BY timestamp DESC")
    fun observeActiveTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE messageHash = :hash LIMIT 1")
    suspend fun getByMessageHash(hash: String): TransactionEntity?

    @Query("SELECT messageHash FROM transactions")
    suspend fun getAllMessageHashes(): List<String>

    @Query(
        """
        SELECT * FROM transactions 
        WHERE isExcludedDuplicate = 0 
          AND timestamp BETWEEN :startMs AND :endMs
          AND type = :type
          AND ABS(amount - :amount) < 0.01
        """
    )
    suspend fun findPotentialDuplicates(
        amount: Double,
        type: String,
        startMs: Long,
        endMs: Long
    ): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE normalizedMerchant = :normalizedMerchant AND isExcludedDuplicate = 0")
    suspend fun getByNormalizedMerchant(normalizedMerchant: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE normalizedMerchant = :normalizedMerchant")
    suspend fun updateCategoryForMerchant(normalizedMerchant: String, categoryId: Long)

    @Query("UPDATE transactions SET isExcludedDuplicate = 1 WHERE id = :id")
    suspend fun markExcludedDuplicate(id: Long)

    @Query("UPDATE transactions SET isRecurring = :isRecurring WHERE id = :id")
    suspend fun updateRecurringFlag(id: Long, isRecurring: Boolean)

    @Query("UPDATE transactions SET linkedRefundToId = :targetId WHERE id = :refundId")
    suspend fun linkRefund(refundId: Long, targetId: Long?)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules ORDER BY displayMerchant ASC")
    fun observeAll(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAllOnce(): List<MerchantRuleEntity>

    @Query("SELECT * FROM merchant_rules WHERE normalizedMerchant = :normalizedMerchant LIMIT 1")
    suspend fun getForMerchant(normalizedMerchant: String): MerchantRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MerchantRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<MerchantRuleEntity>)

    @Delete
    suspend fun delete(rule: MerchantRuleEntity)

    @Query("DELETE FROM merchant_rules")
    suspend fun clearAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY categoryId IS NOT NULL, id ASC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE categoryId IS NULL LIMIT 1")
    suspend fun getOverallBudget(): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getCategoryBudget(categoryId: Long): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("DELETE FROM budgets")
    suspend fun clearAll()
}

@Dao
interface DuplicateCandidateDao {
    @Query("SELECT * FROM duplicate_candidates WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun observePending(): Flow<List<DuplicateCandidateEntity>>

    @Query("SELECT * FROM duplicate_candidates ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<DuplicateCandidateEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(candidate: DuplicateCandidateEntity): Long

    @Query("UPDATE duplicate_candidates SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM duplicate_candidates WHERE transactionIdA = :txId OR transactionIdB = :txId")
    suspend fun deleteForTransaction(txId: Long)

    @Query("DELETE FROM duplicate_candidates")
    suspend fun clearAll()
}
