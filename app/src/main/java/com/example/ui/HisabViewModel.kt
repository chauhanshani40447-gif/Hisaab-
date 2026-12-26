package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BackupRecordEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentMethodEntity
import com.example.data.local.RecurringRuleEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.repo.HisabRepository
import com.example.domain.DateUtils
import com.example.domain.ExportManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UserWorkspaceState(
    val user: UserEntity? = null,
    val expenses: List<ExpenseEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val subcategories: List<SubcategoryEntity> = emptyList(),
    val paymentMethods: List<PaymentMethodEntity> = emptyList(),
    val settings: UserSettingsEntity? = null,
    val backups: List<BackupRecordEntity> = emptyList(),
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val isLoading: Boolean = true
) {
    val currencyCode: String get() = settings?.currencyCode ?: "INR"
    val themeMode: String get() = settings?.themeMode ?: "SYSTEM"
    val categoryMap: Map<Long, CategoryEntity> get() = categories.associateBy { it.id }
    val subcategoryMap: Map<Long, SubcategoryEntity> get() = subcategories.associateBy { it.id }
    val paymentMap: Map<Long, PaymentMethodEntity> get() = paymentMethods.associateBy { it.id }
}

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data object Unauthenticated : AuthUiState
    data class Authenticated(val userId: Long) : AuthUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class HisabViewModel(
    private val repository: HisabRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Checking)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _activeUserId = MutableStateFlow<Long?>(null)

    val workspace: StateFlow<UserWorkspaceState> = _activeUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(UserWorkspaceState(isLoading = false))
            } else {
                val baseFlow = combine(
                    repository.observeUser(uid),
                    repository.observeExpenses(uid),
                    repository.observeCategories(uid),
                    repository.observeSubcategories(uid),
                    repository.observePaymentMethods(uid)
                ) { user, expenses, categories, subcategories, payments ->
                    Quint(user, expenses, categories, subcategories, payments)
                }
                val extraFlow = combine(
                    repository.observeSettings(uid),
                    repository.observeBackups(uid),
                    repository.observeRecurringRules(uid),
                    repository.observeReminders(uid)
                ) { settings, backups, recurring, reminders ->
                    Quad(settings, backups, recurring, reminders)
                }
                combine(baseFlow, extraFlow) { b, e ->
                    UserWorkspaceState(
                        user = b.first,
                        expenses = b.second,
                        categories = b.third,
                        subcategories = b.fourth,
                        paymentMethods = b.fifth,
                        settings = e.first ?: UserSettingsEntity(userId = uid),
                        backups = e.second,
                        recurringRules = e.third,
                        reminders = e.fourth,
                        isLoading = false
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserWorkspaceState(isLoading = true)
        )

    init {
        viewModelScope.launch {
            repository.activeUserIdFlow.collect { uid ->
                if (uid == null) {
                    _activeUserId.value = null
                    _authState.value = AuthUiState.Unauthenticated
                } else {
                    _activeUserId.value = uid
                    _authState.value = AuthUiState.Authenticated(uid)
                    launch(Dispatchers.IO) {
                        val added = repository.processDueRecurringRules(uid)
                        if (added > 0) {
                            _snackbarEvents.tryEmit("$added recurring expense(s) auto-recorded")
                        }
                    }
                }
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            val result = withContext(Dispatchers.IO) { repository.loginUser(email, password) }
            _authBusy.value = false
            result.onSuccess { user ->
                _snackbarEvents.tryEmit("Welcome back, ${user.fullName}")
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to sign in."
            }
        }
    }

    fun register(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            val result = withContext(Dispatchers.IO) { repository.registerUser(fullName, email, password) }
            _authBusy.value = false
            result.onSuccess { user ->
                _snackbarEvents.tryEmit("Account created! Welcome, ${user.fullName}")
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to create account."
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _snackbarEvents.tryEmit("Signed out safely. Your data is preserved.")
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, onDone: (Boolean) -> Unit) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.changePassword(uid, currentPassword, newPassword) }
            result.onSuccess {
                _snackbarEvents.tryEmit("Password updated successfully")
                onDone(true)
            }.onFailure {
                _snackbarEvents.tryEmit(it.message ?: "Could not update password")
                onDone(false)
            }
        }
    }

    fun updateProfileName(name: String) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.updateProfileName(uid, name)
                .onSuccess { _snackbarEvents.tryEmit("Profile updated") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Update failed") }
        }
    }

    // --- Expense CRUD ---
    fun saveExpense(
        existingId: Long = 0L,
        title: String,
        amount: Double,
        categoryId: Long,
        subcategoryId: Long?,
        paymentMethodId: Long,
        dateKey: Int,
        timeHour: Int,
        timeMinute: Int,
        notes: String,
        receiptPath: String?,
        isRecurring: Boolean,
        recurringFrequency: String?,
        createRecurringRule: Boolean,
        createdAt: Long = System.currentTimeMillis(),
        onSuccess: () -> Unit = {}
    ) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            val expense = ExpenseEntity(
                id = existingId,
                userId = uid,
                title = title,
                amount = amount,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                paymentMethodId = paymentMethodId,
                dateKey = dateKey,
                timeHour = timeHour,
                timeMinute = timeMinute,
                notes = notes,
                receiptPath = receiptPath,
                isRecurring = isRecurring,
                recurringFrequency = if (isRecurring) recurringFrequency else null,
                createdAt = createdAt
            )
            repository.saveExpense(expense, createRecurringRule)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (existingId == 0L) "Expense saved" else "Expense updated")
                    onSuccess()
                }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Failed to save expense") }
        }
    }

    fun deleteExpense(expenseId: Long) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.deleteExpense(uid, expenseId)
                .onSuccess { _snackbarEvents.tryEmit("Expense deleted") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Failed to delete expense") }
        }
    }

    // --- Categories & Subcategories ---
    fun addCategory(name: String, iconKey: String, colorHex: Long, budget: Double) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.addCategory(uid, name, iconKey, colorHex, budget)
                .onSuccess { _snackbarEvents.tryEmit("Category \"$name\" added") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not add category") }
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.updateCategory(category)
                .onSuccess { _snackbarEvents.tryEmit("Category updated") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not update category") }
        }
    }

    fun deleteCategory(categoryId: Long) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.deleteCategory(uid, categoryId)
                .onSuccess { _snackbarEvents.tryEmit("Category deleted") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Cannot delete category") }
        }
    }

    fun addSubcategory(categoryId: Long, name: String) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.addSubcategory(uid, categoryId, name)
                .onSuccess { _snackbarEvents.tryEmit("Subcategory \"$name\" added") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not add subcategory") }
        }
    }

    fun renameSubcategory(subcategory: SubcategoryEntity, newName: String) {
        viewModelScope.launch {
            repository.renameSubcategory(subcategory, newName)
                .onSuccess { _snackbarEvents.tryEmit("Subcategory renamed") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not rename subcategory") }
        }
    }

    fun deleteSubcategory(subcategoryId: Long) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.deleteSubcategory(uid, subcategoryId)
                .onSuccess { _snackbarEvents.tryEmit("Subcategory deleted") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not delete subcategory") }
        }
    }

    // --- Settings ---
    fun updateSettings(transform: (UserSettingsEntity) -> UserSettingsEntity) {
        val uid = _activeUserId.value ?: return
        val current = workspace.value.settings ?: UserSettingsEntity(userId = uid)
        viewModelScope.launch {
            repository.updateSettings(transform(current))
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not save settings") }
        }
    }

    // --- Recurring ---
    fun addRecurringRule(
        title: String,
        amount: Double,
        categoryId: Long,
        subcategoryId: Long?,
        paymentMethodId: Long,
        frequency: String,
        nextDueDateKey: Int,
        notes: String
    ) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.addRecurringRule(
                RecurringRuleEntity(
                    userId = uid,
                    title = title,
                    amount = amount,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    paymentMethodId = paymentMethodId,
                    frequency = frequency,
                    nextDueDateKey = nextDueDateKey,
                    notes = notes
                )
            ).onSuccess {
                _snackbarEvents.tryEmit("Recurring expense scheduled")
                if (nextDueDateKey <= DateUtils.todayKey()) {
                    val count = withContext(Dispatchers.IO) { repository.processDueRecurringRules(uid) }
                    if (count > 0) _snackbarEvents.tryEmit("$count due expense(s) recorded")
                }
            }.onFailure { _snackbarEvents.tryEmit(it.message ?: "Failed to schedule recurring expense") }
        }
    }

    fun toggleRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            repository.toggleRecurringRule(rule)
                .onSuccess { _snackbarEvents.tryEmit(if (rule.isActive) "Recurring rule paused" else "Recurring rule resumed") }
        }
    }

    fun deleteRecurringRule(ruleId: Long) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.deleteRecurringRule(uid, ruleId)
                .onSuccess { _snackbarEvents.tryEmit("Recurring rule removed") }
        }
    }

    // --- Reminders ---
    fun addReminder(title: String, amount: Double, dueDateKey: Int, notes: String) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.addReminder(
                ReminderEntity(
                    userId = uid,
                    title = title,
                    amount = amount,
                    dueDateKey = dueDateKey,
                    notes = notes
                )
            ).onSuccess { _snackbarEvents.tryEmit("Reminder added") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Could not add reminder") }
        }
    }

    fun toggleReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.toggleReminder(reminder)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.deleteReminder(reminder)
                .onSuccess { _snackbarEvents.tryEmit("Reminder deleted") }
        }
    }

    // --- Backup & Restore ---
    fun createInAppBackup(label: String) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.createBackupSnapshot(uid, label) }
                .onSuccess { _snackbarEvents.tryEmit("Backup snapshot created (${it.expenseCount} expenses)") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Backup failed") }
        }
    }

    fun restoreFromBackup(record: BackupRecordEntity) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.restoreFromBackupJson(uid, record.jsonContent) }
                .onSuccess { count -> _snackbarEvents.tryEmit("Restored $count expense(s) from \"${record.label}\"") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Restore failed") }
        }
    }

    fun deleteBackup(backupId: Long) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            repository.deleteBackup(uid, backupId)
                .onSuccess { _snackbarEvents.tryEmit("Backup deleted") }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val json = repository.buildBackupJson(uid)
                ExportManager.writeToUri(context, uri, json.toByteArray(Charsets.UTF_8))
            }
            result.onSuccess { _snackbarEvents.tryEmit("Backup file saved successfully") }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: "Failed to save backup file") }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val text = ExportManager.readTextFromUri(context, uri).getOrElse { throw it }
                repository.restoreFromBackupJson(uid, text).getOrElse { throw it }
            }
            result.let {
                _snackbarEvents.tryEmit("Restored $it expense(s) from backup file")
            }
        }
    }

    fun safeRestoreFromUri(context: Context, uri: Uri) {
        val uid = _activeUserId.value ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val text = ExportManager.readTextFromUri(context, uri).getOrThrow()
                    repository.restoreFromBackupJson(uid, text).getOrThrow()
                }
            }.onSuccess { count ->
                _snackbarEvents.tryEmit("Restored $count expense(s) from file")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Invalid backup file")
            }
        }
    }

    fun notifyMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private data class Quint<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
