package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.ExpenseEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExportManager
import com.example.ui.UserWorkspaceState
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.HisabTimePickerDialog
import com.example.ui.components.iconForKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseScreen(
    state: UserWorkspaceState,
    editingExpense: ExpenseEntity?,
    initialDateKey: Int = DateUtils.todayKey(),
    onSave: (
        existingId: Long,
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
        createdAt: Long
    ) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currencySymbol = CurrencyFormatter.symbolFor(state.currencyCode)
    val nowHm = remember { DateUtils.currentTimeHourMinute() }

    var amountText by remember(editingExpense?.id) {
        mutableStateOf(
            editingExpense?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var title by remember(editingExpense?.id) { mutableStateOf(editingExpense?.title.orEmpty()) }
    var selectedCategoryId by remember(editingExpense?.id, state.categories) {
        mutableLongStateOf(editingExpense?.categoryId ?: state.categories.firstOrNull()?.id ?: 0L)
    }
    var selectedSubcategoryId by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.subcategoryId)
    }
    var selectedPaymentId by remember(editingExpense?.id, state.paymentMethods) {
        mutableLongStateOf(editingExpense?.paymentMethodId ?: state.paymentMethods.firstOrNull()?.id ?: 0L)
    }
    var dateKey by remember(editingExpense?.id) { mutableIntStateOf(editingExpense?.dateKey ?: initialDateKey) }
    var timeHour by remember(editingExpense?.id) { mutableIntStateOf(editingExpense?.timeHour ?: nowHm.first) }
    var timeMinute by remember(editingExpense?.id) { mutableIntStateOf(editingExpense?.timeMinute ?: nowHm.second) }
    var notes by remember(editingExpense?.id) { mutableStateOf(editingExpense?.notes.orEmpty()) }
    var receiptPath by remember(editingExpense?.id) { mutableStateOf(editingExpense?.receiptPath) }
    var isRecurring by remember(editingExpense?.id) { mutableStateOf(editingExpense?.isRecurring ?: false) }
    var recurringFrequency by remember(editingExpense?.id) { mutableStateOf(editingExpense?.recurringFrequency ?: "MONTHLY") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var previewReceiptFull by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableSubcategories = remember(state.subcategories, selectedCategoryId) {
        state.subcategories.filter { it.categoryId == selectedCategoryId }
    }

    // Zero-permission Android Photo Picker for receipt/bill image upload
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    ExportManager.copyReceiptToInternalStorage(context, uri)
                }
                if (savedPath != null) {
                    receiptPath = savedPath
                } else {
                    validationError = "Could not attach receipt image. Please try another image."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editingExpense == null) "Add Expense" else "Edit Expense") },
                navigationIcon = {
                    IconButton(onClick = onCancel, modifier = Modifier.testTag("expense_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Amount Card
                HisabCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "EXPENSE AMOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { raw ->
                                if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    amountText = raw
                                    validationError = null
                                }
                            },
                            prefix = {
                                Text(
                                    text = "$currencySymbol ",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            placeholder = { Text("0.00") },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_amount_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it; validationError = null },
                            label = { Text("Expense Title / Description") },
                            placeholder = { Text("e.g., Fresh Vegetables, Petrol Refill") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_title_input")
                        )
                    }
                }

                // Category & Subcategory Selection
                HisabCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Category", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.categories.forEach { cat ->
                                val selected = cat.id == selectedCategoryId
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedCategoryId = cat.id
                                        selectedSubcategoryId = null
                                        validationError = null
                                    },
                                    label = { Text(cat.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = iconForKey(cat.iconKey),
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.secondary else Color(cat.colorHex),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("select_category_${cat.id}")
                                )
                            }
                        }

                        if (availableSubcategories.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Subcategory (Optional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableSubcategories.forEach { sub ->
                                    FilterChip(
                                        selected = selectedSubcategoryId == sub.id,
                                        onClick = {
                                            selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                        },
                                        label = { Text(sub.name) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Date, Time & Payment Method
                HisabCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Date & Time", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.weight(1f).testTag("expense_date_button")
                            ) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(DateUtils.formatDisplayDate(dateKey))
                            }
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier.weight(1f).testTag("expense_time_button")
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(DateUtils.formatTime(timeHour, timeMinute))
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("Payment Method", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.paymentMethods.forEach { pm ->
                                FilterChip(
                                    selected = selectedPaymentId == pm.id,
                                    onClick = { selectedPaymentId = pm.id },
                                    label = { Text(pm.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = iconForKey(pm.iconKey),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Notes, Receipt Image & Recurring Toggle
                HisabCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Optional Notes") },
                            placeholder = { Text("Store name, bill number, family member...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Receipt Image Picker (Zero-permission Photo Picker)
                        Text("Receipt / Bill Image (Optional)", style = MaterialTheme.typography.titleSmall)
                        if (receiptPath != null && File(receiptPath!!).exists()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { previewReceiptFull = true }
                            ) {
                                AsyncImage(
                                    model = File(receiptPath!!),
                                    contentDescription = "Attached receipt image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xAA000000),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                ) {
                                    IconButton(onClick = { receiptPath = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove receipt", tint = Color.White)
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth().testTag("attach_receipt_button")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Attach Receipt / Bill Photo")
                            }
                        }

                        // Recurring Toggle (only creates new rule when adding)
                        if (editingExpense == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Recurring Expense", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Auto-record on schedule",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                            }
                            AnimatedVisibility(visible = isRecurring) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEach { freq ->
                                        FilterChip(
                                            selected = recurringFrequency == freq,
                                            onClick = { recurringFrequency = freq },
                                            label = { Text(freq.lowercase().replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("cancel_expense_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val parsed = amountText.toDoubleOrNull()
                            when {
                                parsed == null || parsed <= 0.0 -> validationError = "Please enter an amount greater than 0."
                                title.trim().isEmpty() -> validationError = "Please enter an expense title."
                                selectedCategoryId <= 0L -> validationError = "Please select a category."
                                selectedPaymentId <= 0L -> validationError = "Please select a payment method."
                                else -> onSave(
                                    editingExpense?.id ?: 0L,
                                    title.trim(),
                                    parsed,
                                    selectedCategoryId,
                                    selectedSubcategoryId,
                                    selectedPaymentId,
                                    dateKey,
                                    timeHour,
                                    timeMinute,
                                    notes.trim(),
                                    receiptPath,
                                    isRecurring,
                                    if (isRecurring) recurringFrequency else null,
                                    editingExpense == null && isRecurring,
                                    editingExpense?.createdAt ?: System.currentTimeMillis()
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("save_expense_button")
                    ) {
                        Text(if (editingExpense == null) "Save Expense" else "Update Expense")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDatePicker) {
        HisabDatePickerDialog(
            initialDateKey = dateKey,
            onDateSelected = {
                dateKey = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        HisabTimePickerDialog(
            initialHour = timeHour,
            initialMinute = timeMinute,
            onTimeSelected = { h, m ->
                timeHour = h
                timeMinute = m
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (previewReceiptFull && receiptPath != null) {
        Dialog(onDismissRequest = { previewReceiptFull = false }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = File(receiptPath!!),
                    contentDescription = "Full receipt preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(420.dp)
                )
                IconButton(
                    onClick = { previewReceiptFull = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = Color.White)
                }
            }
        }
    }
}
