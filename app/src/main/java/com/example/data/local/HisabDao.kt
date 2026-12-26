package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabDao {

    // --- Users ---
    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Long): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: Long): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity)

    // --- Categories ---
    @Query("SELECT * FROM categories WHERE userId = :userId ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(userId: Long): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE userId = :userId ORDER BY sortOrder ASC, name ASC")
    suspend fun getCategoriesOnce(userId: Long): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :categoryId AND userId = :userId")
    suspend fun deleteCategory(categoryId: Long, userId: Long)

    @Query("SELECT COUNT(*) FROM expenses WHERE userId = :userId AND categoryId = :categoryId")
    suspend fun countExpensesForCategory(userId: Long, categoryId: Long): Int

    @Query("DELETE FROM categories WHERE userId = :userId")
    suspend fun deleteAllCategoriesForUser(userId: Long)

    // --- Subcategories ---
    @Query("SELECT * FROM subcategories WHERE userId = :userId ORDER BY name ASC")
    fun observeSubcategories(userId: Long): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories WHERE userId = :userId ORDER BY name ASC")
    suspend fun getSubcategoriesOnce(userId: Long): List<SubcategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategory(subcategory: SubcategoryEntity): Long

    @Update
    suspend fun updateSubcategory(subcategory: SubcategoryEntity)

    @Query("DELETE FROM subcategories WHERE id = :subcategoryId AND userId = :userId")
    suspend fun deleteSubcategory(subcategoryId: Long, userId: Long)

    @Query("UPDATE expenses SET subcategoryId = NULL WHERE userId = :userId AND subcategoryId = :subcategoryId")
    suspend fun clearSubcategoryFromExpenses(userId: Long, subcategoryId: Long)

    // --- Payment Methods ---
    @Query("SELECT * FROM payment_methods WHERE userId = :userId ORDER BY id ASC")
    fun observePaymentMethods(userId: Long): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE userId = :userId ORDER BY id ASC")
    suspend fun getPaymentMethodsOnce(userId: Long): List<PaymentMethodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethod(method: PaymentMethodEntity): Long

    // --- Expenses ---
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY dateKey DESC, timeHour DESC, timeMinute DESC, id DESC")
    fun observeExpenses(userId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY dateKey DESC, timeHour DESC, timeMinute DESC, id DESC")
    suspend fun getExpensesOnce(userId: Long): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :expenseId AND userId = :userId LIMIT 1")
    suspend fun getExpenseById(expenseId: Long, userId: Long): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId AND userId = :userId")
    suspend fun deleteExpense(expenseId: Long, userId: Long)

    @Query("DELETE FROM expenses WHERE userId = :userId")
    suspend fun deleteAllExpensesForUser(userId: Long)

    @Query("DELETE FROM payment_methods WHERE userId = :userId")
    suspend fun deleteAllPaymentMethodsForUser(userId: Long)

    // --- User Settings ---
    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: Long): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettingsOnce(userId: Long): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)

    // --- Backups ---
    @Query("SELECT * FROM backup_records WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeBackups(userId: Long): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: BackupRecordEntity): Long

    @Query("DELETE FROM backup_records WHERE id = :backupId AND userId = :userId")
    suspend fun deleteBackup(backupId: Long, userId: Long)

    // --- Recurring Rules ---
    @Query("SELECT * FROM recurring_rules WHERE userId = :userId ORDER BY nextDueDateKey ASC, id DESC")
    fun observeRecurringRules(userId: Long): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE userId = :userId AND isActive = 1")
    suspend fun getActiveRecurringRulesOnce(userId: Long): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRule(rule: RecurringRuleEntity): Long

    @Update
    suspend fun updateRecurringRule(rule: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules WHERE id = :ruleId AND userId = :userId")
    suspend fun deleteRecurringRule(ruleId: Long, userId: Long)

    @Query("DELETE FROM recurring_rules WHERE userId = :userId")
    suspend fun deleteAllRecurringRulesForUser(userId: Long)

    // --- Reminders ---
    @Query("SELECT * FROM reminders WHERE userId = :userId ORDER BY isCompleted ASC, dueDateKey ASC, id DESC")
    fun observeReminders(userId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE userId = :userId ORDER BY isCompleted ASC, dueDateKey ASC, id DESC")
    suspend fun getRemindersOnce(userId: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE userId = :userId")
    suspend fun deleteAllRemindersForUser(userId: Long)
}
