package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["userId"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val monthlyBudget: Double = 0.0,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "subcategories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"]), Index(value = ["categoryId"])]
)
data class SubcategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val categoryId: Long,
    val name: String,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "payment_methods",
    indices = [Index(value = ["userId"])]
)
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val name: String,
    val iconKey: String,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "dateKey"]),
        Index(value = ["userId", "categoryId"]),
        Index(value = ["userId", "paymentMethodId"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val title: String,
    val amount: Double,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val paymentMethodId: Long,
    /** Local timezone date integer formatted as YYYYMMDD (e.g., 20261225). */
    val dateKey: Int,
    val timeHour: Int = 12,
    val timeMinute: Int = 0,
    val notes: String = "",
    val receiptPath: String? = null,
    val isRecurring: Boolean = false,
    val recurringFrequency: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: Long,
    val currencyCode: String = "INR",
    val monthlyBudget: Double = 25000.0,
    val themeMode: String = "SYSTEM",
    val showSummaryCards: Boolean = true,
    val showDailyGraph: Boolean = true,
    val showMonthlyGraph: Boolean = true,
    val showCategorySummary: Boolean = true,
    val showSavingsInsight: Boolean = true,
    val monthlyIncomeEstimate: Double = 0.0,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "backup_records",
    indices = [Index(value = ["userId"])]
)
data class BackupRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val label: String,
    val expenseCount: Int,
    val categoryCount: Int,
    val totalAmount: Double,
    val jsonContent: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurring_rules",
    indices = [Index(value = ["userId"])]
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val title: String,
    val amount: Double,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val paymentMethodId: Long,
    /** DAILY, WEEKLY, MONTHLY, YEARLY */
    val frequency: String,
    val nextDueDateKey: Int,
    val lastProcessedDateKey: Int? = null,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reminders",
    indices = [Index(value = ["userId"])]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val title: String,
    val amount: Double,
    val dueDateKey: Int,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
