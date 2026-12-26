package com.example.data.repo

import com.example.data.local.BackupRecordEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DefaultSeedData
import com.example.data.local.ExpenseEntity
import com.example.data.local.HisabDao
import com.example.data.local.PaymentMethodEntity
import com.example.data.local.RecurringRuleEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.SessionManager
import com.example.data.local.SubcategoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.security.PasswordHasher
import com.example.domain.DateUtils
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class HisabRepository(
    private val dao: HisabDao,
    private val sessionManager: SessionManager
) {
    val activeUserIdFlow: Flow<Long?> = sessionManager.activeUserId

    // --- Authentication ---
    suspend fun registerUser(fullName: String, email: String, password: String): Result<UserEntity> {
        return runCatching {
            val cleanName = fullName.trim()
            val cleanEmail = email.trim().lowercase()
            require(cleanName.length >= 2) { "Please enter your full name." }
            require(isValidEmail(cleanEmail)) { "Please enter a valid email address." }
            require(password.length >= 6) { "Password must be at least 6 characters." }
            if (dao.getUserByEmail(cleanEmail) != null) {
                error("An account with this email already exists.")
            }

            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(password, salt)
            val userId = dao.insertUser(
                UserEntity(
                    fullName = cleanName,
                    email = cleanEmail,
                    passwordHash = hash,
                    passwordSalt = salt
                )
            )
            seedDefaultsForUser(userId)
            sessionManager.setActiveUser(userId)
            dao.getUserById(userId) ?: error("Failed to create account.")
        }
    }

    suspend fun loginUser(email: String, password: String): Result<UserEntity> {
        return runCatching {
            val cleanEmail = email.trim().lowercase()
            require(isValidEmail(cleanEmail)) { "Please enter a valid email address." }
            require(password.isNotEmpty()) { "Please enter your password." }

            val user = dao.getUserByEmail(cleanEmail)
                ?: error("Invalid email or password.")
            if (!PasswordHasher.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
                error("Invalid email or password.")
            }
            ensureDefaultsExist(user.id)
            sessionManager.setActiveUser(user.id)
            user
        }
    }

    suspend fun changePassword(userId: Long, currentPassword: String, newPassword: String): Result<Unit> {
        return runCatching {
            require(newPassword.length >= 6) { "New password must be at least 6 characters." }
            val user = dao.getUserById(userId) ?: error("User account not found.")
            if (!PasswordHasher.verifyPassword(currentPassword, user.passwordSalt, user.passwordHash)) {
                error("Current password is incorrect.")
            }
            val newSalt = PasswordHasher.generateSalt()
            val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
            dao.updateUser(user.copy(passwordHash = newHash, passwordSalt = newSalt))
        }
    }

    suspend fun updateProfileName(userId: Long, fullName: String): Result<Unit> {
        return runCatching {
            val clean = fullName.trim()
            require(clean.length >= 2) { "Name must be at least 2 characters." }
            val user = dao.getUserById(userId) ?: error("User not found.")
            dao.updateUser(user.copy(fullName = clean))
        }
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    private suspend fun seedDefaultsForUser(userId: Long) {
        DefaultSeedData.categories.forEachIndexed { index, seed ->
            val catId = dao.insertCategory(
                CategoryEntity(
                    userId = userId,
                    name = seed.name,
                    iconKey = seed.iconKey,
                    colorHex = seed.colorHex,
                    isDefault = true,
                    monthlyBudget = seed.defaultBudget,
                    sortOrder = index
                )
            )
            seed.subcategories.forEach { subName ->
                dao.insertSubcategory(
                    SubcategoryEntity(
                        userId = userId,
                        categoryId = catId,
                        name = subName,
                        isDefault = true
                    )
                )
            }
        }
        DefaultSeedData.paymentMethods.forEach { pm ->
            dao.insertPaymentMethod(
                PaymentMethodEntity(
                    userId = userId,
                    name = pm.name,
                    iconKey = pm.iconKey,
                    isDefault = true
                )
            )
        }
        dao.upsertSettings(UserSettingsEntity(userId = userId))
    }

    private suspend fun ensureDefaultsExist(userId: Long) {
        if (dao.getCategoriesOnce(userId).isEmpty() || dao.getPaymentMethodsOnce(userId).isEmpty()) {
            if (dao.getCategoriesOnce(userId).isEmpty()) {
                DefaultSeedData.categories.forEachIndexed { index, seed ->
                    val catId = dao.insertCategory(
                        CategoryEntity(
                            userId = userId,
                            name = seed.name,
                            iconKey = seed.iconKey,
                            colorHex = seed.colorHex,
                            isDefault = true,
                            monthlyBudget = seed.defaultBudget,
                            sortOrder = index
                        )
                    )
                    seed.subcategories.forEach { subName ->
                        dao.insertSubcategory(
                            SubcategoryEntity(
                                userId = userId,
                                categoryId = catId,
                                name = subName,
                                isDefault = true
                            )
                        )
                    }
                }
            }
            if (dao.getPaymentMethodsOnce(userId).isEmpty()) {
                DefaultSeedData.paymentMethods.forEach { pm ->
                    dao.insertPaymentMethod(
                        PaymentMethodEntity(userId = userId, name = pm.name, iconKey = pm.iconKey, isDefault = true)
                    )
                }
            }
        }
        if (dao.getSettingsOnce(userId) == null) {
            dao.upsertSettings(UserSettingsEntity(userId = userId))
        }
    }

    // --- Reactive Streams (Strictly Scoped to User) ---
    fun observeUser(userId: Long): Flow<UserEntity?> = dao.observeUser(userId)
    fun observeExpenses(userId: Long): Flow<List<ExpenseEntity>> = dao.observeExpenses(userId)
    fun observeCategories(userId: Long): Flow<List<CategoryEntity>> = dao.observeCategories(userId)
    fun observeSubcategories(userId: Long): Flow<List<SubcategoryEntity>> = dao.observeSubcategories(userId)
    fun observePaymentMethods(userId: Long): Flow<List<PaymentMethodEntity>> = dao.observePaymentMethods(userId)
    fun observeSettings(userId: Long): Flow<UserSettingsEntity?> = dao.observeSettings(userId)
    fun observeBackups(userId: Long): Flow<List<BackupRecordEntity>> = dao.observeBackups(userId)
    fun observeRecurringRules(userId: Long): Flow<List<RecurringRuleEntity>> = dao.observeRecurringRules(userId)
    fun observeReminders(userId: Long): Flow<List<ReminderEntity>> = dao.observeReminders(userId)

    // --- Expenses ---
    suspend fun saveExpense(expense: ExpenseEntity, createRecurringRule: Boolean = false): Result<Long> {
        return runCatching {
            require(expense.userId > 0L) { "Please sign in first." }
            require(expense.amount > 0.0 && expense.amount < 1_000_000_000.0) { "Enter a valid expense amount." }
            require(expense.title.trim().isNotEmpty()) { "Please enter an expense title." }
            require(expense.categoryId > 0L) { "Please select a category." }
            require(expense.paymentMethodId > 0L) { "Please select a payment method." }

            val now = System.currentTimeMillis()
            val cleaned = expense.copy(
                title = expense.title.trim(),
                notes = expense.notes.trim(),
                updatedAt = now,
                createdAt = if (expense.id == 0L) now else expense.createdAt
            )
            val id = if (cleaned.id == 0L) {
                dao.insertExpense(cleaned)
            } else {
                dao.updateExpense(cleaned)
                cleaned.id
            }

            if (createRecurringRule && cleaned.isRecurring && !cleaned.recurringFrequency.isNullOrBlank()) {
                val nextKey = DateUtils.advanceRecurringDate(cleaned.dateKey, cleaned.recurringFrequency)
                dao.insertRecurringRule(
                    RecurringRuleEntity(
                        userId = cleaned.userId,
                        title = cleaned.title,
                        amount = cleaned.amount,
                        categoryId = cleaned.categoryId,
                        subcategoryId = cleaned.subcategoryId,
                        paymentMethodId = cleaned.paymentMethodId,
                        frequency = cleaned.recurringFrequency,
                        nextDueDateKey = nextKey,
                        lastProcessedDateKey = cleaned.dateKey,
                        notes = cleaned.notes,
                        isActive = true
                    )
                )
            }
            id
        }
    }

    suspend fun deleteExpense(userId: Long, expenseId: Long): Result<Unit> = runCatching {
        dao.deleteExpense(expenseId, userId)
    }

    // --- Categories & Subcategories ---
    suspend fun addCategory(userId: Long, name: String, iconKey: String, colorHex: Long, budget: Double): Result<Long> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Category name is required." }
        require(budget >= 0.0) { "Budget cannot be negative." }
        val existing = dao.getCategoriesOnce(userId)
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) {
            error("Category \"$clean\" already exists.")
        }
        dao.insertCategory(
            CategoryEntity(
                userId = userId,
                name = clean,
                iconKey = iconKey,
                colorHex = colorHex,
                isDefault = false,
                monthlyBudget = budget,
                sortOrder = existing.size
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity): Result<Unit> = runCatching {
        val clean = category.name.trim()
        require(clean.isNotEmpty()) { "Category name cannot be empty." }
        require(category.monthlyBudget >= 0.0) { "Budget cannot be negative." }
        dao.updateCategory(category.copy(name = clean))
    }

    suspend fun deleteCategory(userId: Long, categoryId: Long): Result<Unit> = runCatching {
        val usedCount = dao.countExpensesForCategory(userId, categoryId)
        if (usedCount > 0) {
            error("Cannot delete category with $usedCount recorded expense(s). Reassign or delete those expenses first.")
        }
        dao.deleteCategory(categoryId, userId)
    }

    suspend fun addSubcategory(userId: Long, categoryId: Long, name: String): Result<Long> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Subcategory name is required." }
        val existing = dao.getSubcategoriesOnce(userId).filter { it.categoryId == categoryId }
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) {
            error("Subcategory \"$clean\" already exists.")
        }
        dao.insertSubcategory(
            SubcategoryEntity(userId = userId, categoryId = categoryId, name = clean, isDefault = false)
        )
    }

    suspend fun renameSubcategory(subcategory: SubcategoryEntity, newName: String): Result<Unit> = runCatching {
        val clean = newName.trim()
        require(clean.isNotEmpty()) { "Subcategory name cannot be empty." }
        dao.updateSubcategory(subcategory.copy(name = clean))
    }

    suspend fun deleteSubcategory(userId: Long, subcategoryId: Long): Result<Unit> = runCatching {
        dao.clearSubcategoryFromExpenses(userId, subcategoryId)
        dao.deleteSubcategory(subcategoryId, userId)
    }

    // --- Settings ---
    suspend fun updateSettings(settings: UserSettingsEntity): Result<Unit> = runCatching {
        dao.upsertSettings(settings.copy(updatedAt = System.currentTimeMillis()))
    }

    // --- Recurring Rules ---
    suspend fun addRecurringRule(rule: RecurringRuleEntity): Result<Long> = runCatching {
        require(rule.title.trim().isNotEmpty()) { "Title is required." }
        require(rule.amount > 0.0) { "Amount must be greater than zero." }
        dao.insertRecurringRule(rule.copy(title = rule.title.trim(), notes = rule.notes.trim()))
    }

    suspend fun toggleRecurringRule(rule: RecurringRuleEntity): Result<Unit> = runCatching {
        dao.updateRecurringRule(rule.copy(isActive = !rule.isActive))
    }

    suspend fun deleteRecurringRule(userId: Long, ruleId: Long): Result<Unit> = runCatching {
        dao.deleteRecurringRule(ruleId, userId)
    }

    /** Generates any due recurring expenses up to [todayKey] without creating duplicates. */
    suspend fun processDueRecurringRules(userId: Long, todayKey: Int = DateUtils.todayKey()): Int {
        val activeRules = dao.getActiveRecurringRulesOnce(userId)
        var created = 0
        for (rule in activeRules) {
            var nextDue = rule.nextDueDateKey
            var lastProcessed = rule.lastProcessedDateKey
            var safety = 0
            while (nextDue <= todayKey && safety < 24) {
                if (lastProcessed != nextDue) {
                    dao.insertExpense(
                        ExpenseEntity(
                            userId = userId,
                            title = rule.title,
                            amount = rule.amount,
                            categoryId = rule.categoryId,
                            subcategoryId = rule.subcategoryId,
                            paymentMethodId = rule.paymentMethodId,
                            dateKey = nextDue,
                            timeHour = 9,
                            timeMinute = 0,
                            notes = if (rule.notes.isBlank()) "Auto-added (${rule.frequency.lowercase()})" else rule.notes,
                            isRecurring = true,
                            recurringFrequency = rule.frequency
                        )
                    )
                    lastProcessed = nextDue
                    created++
                }
                nextDue = DateUtils.advanceRecurringDate(nextDue, rule.frequency)
                safety++
            }
            if (nextDue != rule.nextDueDateKey || lastProcessed != rule.lastProcessedDateKey) {
                dao.updateRecurringRule(rule.copy(nextDueDateKey = nextDue, lastProcessedDateKey = lastProcessed))
            }
        }
        return created
    }

    // --- Reminders ---
    suspend fun addReminder(reminder: ReminderEntity): Result<Long> = runCatching {
        require(reminder.title.trim().isNotEmpty()) { "Reminder title is required." }
        dao.insertReminder(reminder.copy(title = reminder.title.trim(), notes = reminder.notes.trim()))
    }

    suspend fun toggleReminder(reminder: ReminderEntity): Result<Unit> = runCatching {
        dao.updateReminder(reminder.copy(isCompleted = !reminder.isCompleted))
    }

    suspend fun deleteReminder(reminder: ReminderEntity): Result<Unit> = runCatching {
        dao.deleteReminder(reminder)
    }

    // --- Backup & Restore (Full JSON Snapshot + Local History) ---
    suspend fun buildBackupJson(userId: Long): String {
        val cats = dao.getCategoriesOnce(userId)
        val subs = dao.getSubcategoriesOnce(userId)
        val methods = dao.getPaymentMethodsOnce(userId)
        val expenses = dao.getExpensesOnce(userId)
        val settings = dao.getSettingsOnce(userId)
        val recurring = dao.getActiveRecurringRulesOnce(userId)
        val reminders = dao.getRemindersOnce(userId)

        val root = JSONObject()
        root.put("app", "HisabBook")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val catArr = JSONArray()
        cats.forEach { c ->
            catArr.put(JSONObject().apply {
                put("oldId", c.id)
                put("name", c.name)
                put("iconKey", c.iconKey)
                put("colorHex", c.colorHex)
                put("isDefault", c.isDefault)
                put("monthlyBudget", c.monthlyBudget)
                put("sortOrder", c.sortOrder)
            })
        }
        root.put("categories", catArr)

        val subArr = JSONArray()
        subs.forEach { s ->
            subArr.put(JSONObject().apply {
                put("oldId", s.id)
                put("oldCategoryId", s.categoryId)
                put("name", s.name)
                put("isDefault", s.isDefault)
            })
        }
        root.put("subcategories", subArr)

        val pmArr = JSONArray()
        methods.forEach { pm ->
            pmArr.put(JSONObject().apply {
                put("oldId", pm.id)
                put("name", pm.name)
                put("iconKey", pm.iconKey)
                put("isDefault", pm.isDefault)
            })
        }
        root.put("paymentMethods", pmArr)

        val expArr = JSONArray()
        expenses.forEach { e ->
            expArr.put(JSONObject().apply {
                put("title", e.title)
                put("amount", e.amount)
                put("oldCategoryId", e.categoryId)
                put("oldSubcategoryId", e.subcategoryId ?: JSONObject.NULL)
                put("oldPaymentMethodId", e.paymentMethodId)
                put("dateKey", e.dateKey)
                put("timeHour", e.timeHour)
                put("timeMinute", e.timeMinute)
                put("notes", e.notes)
                put("isRecurring", e.isRecurring)
                put("recurringFrequency", e.recurringFrequency ?: JSONObject.NULL)
                put("createdAt", e.createdAt)
            })
        }
        root.put("expenses", expArr)

        if (settings != null) {
            root.put("settings", JSONObject().apply {
                put("currencyCode", settings.currencyCode)
                put("monthlyBudget", settings.monthlyBudget)
                put("themeMode", settings.themeMode)
                put("showSummaryCards", settings.showSummaryCards)
                put("showDailyGraph", settings.showDailyGraph)
                put("showMonthlyGraph", settings.showMonthlyGraph)
                put("showCategorySummary", settings.showCategorySummary)
                put("showSavingsInsight", settings.showSavingsInsight)
                put("monthlyIncomeEstimate", settings.monthlyIncomeEstimate)
                put("reminderEnabled", settings.reminderEnabled)
                put("reminderHour", settings.reminderHour)
                put("reminderMinute", settings.reminderMinute)
            })
        }

        val recArr = JSONArray()
        recurring.forEach { r ->
            recArr.put(JSONObject().apply {
                put("title", r.title)
                put("amount", r.amount)
                put("oldCategoryId", r.categoryId)
                put("oldSubcategoryId", r.subcategoryId ?: JSONObject.NULL)
                put("oldPaymentMethodId", r.paymentMethodId)
                put("frequency", r.frequency)
                put("nextDueDateKey", r.nextDueDateKey)
                put("notes", r.notes)
                put("isActive", r.isActive)
            })
        }
        root.put("recurringRules", recArr)

        val remArr = JSONArray()
        reminders.forEach { r ->
            remArr.put(JSONObject().apply {
                put("title", r.title)
                put("amount", r.amount)
                put("dueDateKey", r.dueDateKey)
                put("notes", r.notes)
                put("isCompleted", r.isCompleted)
            })
        }
        root.put("reminders", remArr)

        return root.toString(2)
    }

    suspend fun createBackupSnapshot(userId: Long, label: String): Result<BackupRecordEntity> = runCatching {
        val json = buildBackupJson(userId)
        val expenses = dao.getExpensesOnce(userId)
        val cats = dao.getCategoriesOnce(userId)
        val total = expenses.sumOf { it.amount }
        val record = BackupRecordEntity(
            userId = userId,
            label = label.ifBlank { "Backup ${DateUtils.formatDisplayDate(DateUtils.todayKey())}" },
            expenseCount = expenses.size,
            categoryCount = cats.size,
            totalAmount = total,
            jsonContent = json
        )
        val id = dao.insertBackup(record)
        record.copy(id = id)
    }

    suspend fun deleteBackup(userId: Long, backupId: Long): Result<Unit> = runCatching {
        dao.deleteBackup(backupId, userId)
    }

    suspend fun restoreFromBackupJson(userId: Long, jsonText: String): Result<Int> = runCatching {
        val root = JSONObject(jsonText)
        require(root.optString("app") == "HisabBook") { "Invalid backup file: not a HisabBook snapshot." }

        val catArr = root.getJSONArray("categories")
        val subArr = root.optJSONArray("subcategories") ?: JSONArray()
        val pmArr = root.getJSONArray("paymentMethods")
        val expArr = root.getJSONArray("expenses")
        val recArr = root.optJSONArray("recurringRules") ?: JSONArray()
        val remArr = root.optJSONArray("reminders") ?: JSONArray()

        // Clear existing user data cleanly before re-inserting restored records
        dao.deleteAllExpensesForUser(userId)
        dao.deleteAllRecurringRulesForUser(userId)
        dao.deleteAllRemindersForUser(userId)
        dao.deleteAllCategoriesForUser(userId)
        dao.deleteAllPaymentMethodsForUser(userId)

        val catIdMap = mutableMapOf<Long, Long>()
        for (i in 0 until catArr.length()) {
            val o = catArr.getJSONObject(i)
            val newId = dao.insertCategory(
                CategoryEntity(
                    userId = userId,
                    name = o.getString("name"),
                    iconKey = o.optString("iconKey", "category"),
                    colorHex = o.optLong("colorHex", 0xFF0F2942),
                    isDefault = o.optBoolean("isDefault", false),
                    monthlyBudget = o.optDouble("monthlyBudget", 0.0),
                    sortOrder = o.optInt("sortOrder", i)
                )
            )
            catIdMap[o.getLong("oldId")] = newId
        }
        val fallbackCatId = catIdMap.values.firstOrNull() ?: error("Backup contains no categories.")

        val subIdMap = mutableMapOf<Long, Long>()
        for (i in 0 until subArr.length()) {
            val o = subArr.getJSONObject(i)
            val mappedCat = catIdMap[o.getLong("oldCategoryId")] ?: continue
            val newSubId = dao.insertSubcategory(
                SubcategoryEntity(
                    userId = userId,
                    categoryId = mappedCat,
                    name = o.getString("name"),
                    isDefault = o.optBoolean("isDefault", false)
                )
            )
            subIdMap[o.getLong("oldId")] = newSubId
        }

        val pmIdMap = mutableMapOf<Long, Long>()
        for (i in 0 until pmArr.length()) {
            val o = pmArr.getJSONObject(i)
            val newPmId = dao.insertPaymentMethod(
                PaymentMethodEntity(
                    userId = userId,
                    name = o.getString("name"),
                    iconKey = o.optString("iconKey", "wallet"),
                    isDefault = o.optBoolean("isDefault", false)
                )
            )
            pmIdMap[o.getLong("oldId")] = newPmId
        }
        val fallbackPmId = pmIdMap.values.firstOrNull() ?: error("Backup contains no payment methods.")

        for (i in 0 until expArr.length()) {
            val o = expArr.getJSONObject(i)
            val oldSub = if (o.isNull("oldSubcategoryId")) null else o.optLong("oldSubcategoryId")
            dao.insertExpense(
                ExpenseEntity(
                    userId = userId,
                    title = o.getString("title"),
                    amount = o.getDouble("amount"),
                    categoryId = catIdMap[o.getLong("oldCategoryId")] ?: fallbackCatId,
                    subcategoryId = oldSub?.let { subIdMap[it] },
                    paymentMethodId = pmIdMap[o.getLong("oldPaymentMethodId")] ?: fallbackPmId,
                    dateKey = o.getInt("dateKey"),
                    timeHour = o.optInt("timeHour", 12),
                    timeMinute = o.optInt("timeMinute", 0),
                    notes = o.optString("notes", ""),
                    isRecurring = o.optBoolean("isRecurring", false),
                    recurringFrequency = if (o.isNull("recurringFrequency")) null else o.optString("recurringFrequency"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        for (i in 0 until recArr.length()) {
            val o = recArr.getJSONObject(i)
            val oldSub = if (o.isNull("oldSubcategoryId")) null else o.optLong("oldSubcategoryId")
            dao.insertRecurringRule(
                RecurringRuleEntity(
                    userId = userId,
                    title = o.getString("title"),
                    amount = o.getDouble("amount"),
                    categoryId = catIdMap[o.getLong("oldCategoryId")] ?: fallbackCatId,
                    subcategoryId = oldSub?.let { subIdMap[it] },
                    paymentMethodId = pmIdMap[o.getLong("oldPaymentMethodId")] ?: fallbackPmId,
                    frequency = o.optString("frequency", "MONTHLY"),
                    nextDueDateKey = o.getInt("nextDueDateKey"),
                    notes = o.optString("notes", ""),
                    isActive = o.optBoolean("isActive", true)
                )
            )
        }

        for (i in 0 until remArr.length()) {
            val o = remArr.getJSONObject(i)
            dao.insertReminder(
                ReminderEntity(
                    userId = userId,
                    title = o.getString("title"),
                    amount = o.optDouble("amount", 0.0),
                    dueDateKey = o.getInt("dueDateKey"),
                    notes = o.optString("notes", ""),
                    isCompleted = o.optBoolean("isCompleted", false)
                )
            )
        }

        root.optJSONObject("settings")?.let { s ->
            dao.upsertSettings(
                UserSettingsEntity(
                    userId = userId,
                    currencyCode = s.optString("currencyCode", "INR"),
                    monthlyBudget = s.optDouble("monthlyBudget", 25000.0),
                    themeMode = s.optString("themeMode", "SYSTEM"),
                    showSummaryCards = s.optBoolean("showSummaryCards", true),
                    showDailyGraph = s.optBoolean("showDailyGraph", true),
                    showMonthlyGraph = s.optBoolean("showMonthlyGraph", true),
                    showCategorySummary = s.optBoolean("showCategorySummary", true),
                    showSavingsInsight = s.optBoolean("showSavingsInsight", true),
                    monthlyIncomeEstimate = s.optDouble("monthlyIncomeEstimate", 0.0),
                    reminderEnabled = s.optBoolean("reminderEnabled", false),
                    reminderHour = s.optInt("reminderHour", 20),
                    reminderMinute = s.optInt("reminderMinute", 0)
                )
            )
        }
        expArr.length()
    }

    private fun isValidEmail(email: String): Boolean {
        return email.length >= 5 && email.contains('@') && email.contains('.') && !email.contains(' ')
    }
}
