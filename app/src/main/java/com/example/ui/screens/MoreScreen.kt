package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.UserSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.UserWorkspaceState
import com.example.ui.components.HisabCard

enum class MoreToolDestination { NONE, BUDGETS, RECURRING, REMINDERS, EXPORT_BACKUP }

@Composable
fun MoreScreen(
    state: UserWorkspaceState,
    onOpenTool: (MoreToolDestination) -> Unit,
    onUpdateSettings: ((UserSettingsEntity) -> UserSettingsEntity) -> Unit,
    onUpdateName: (String) -> Unit,
    onChangePassword: (String, String, (Boolean) -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    val settings = state.settings
    var showEditName by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showCustomizeDashboard by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 800.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Account & Tools", style = MaterialTheme.typography.headlineLarge) }

            // User Profile Card
            item {
                HisabCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (state.user?.fullName?.firstOrNull() ?: 'H').uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(state.user?.fullName ?: "Account", style = MaterialTheme.typography.titleLarge)
                            Text(state.user?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { showEditName = true }) { Text("Edit") }
                    }
                }
            }

            // Financial Tools Navigation
            item { Text("Planning & Exports", style = MaterialTheme.typography.titleMedium) }
            item {
                ToolNavCard(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "Budgets & Alerts",
                    subtitle = "Monthly & category limits with 80% / 100% warnings",
                    onClick = { onOpenTool(MoreToolDestination.BUDGETS) },
                    testTag = "open_budgets_tool"
                )
            }
            item {
                ToolNavCard(
                    icon = Icons.Filled.Repeat,
                    title = "Recurring Expenses",
                    subtitle = "${state.recurringRules.count { it.isActive }} active rule(s) auto-scheduled",
                    onClick = { onOpenTool(MoreToolDestination.RECURRING) },
                    testTag = "open_recurring_tool"
                )
            }
            item {
                ToolNavCard(
                    icon = Icons.Filled.NotificationsActive,
                    title = "Expense Reminders",
                    subtitle = "${state.reminders.count { !it.isCompleted }} pending reminder(s)",
                    onClick = { onOpenTool(MoreToolDestination.REMINDERS) },
                    testTag = "open_reminders_tool"
                )
            }
            item {
                ToolNavCard(
                    icon = Icons.Filled.Backup,
                    title = "Export, Print & Backup",
                    subtitle = "PDF, Excel (.xlsx), CSV, Print, and JSON restore",
                    onClick = { onOpenTool(MoreToolDestination.EXPORT_BACKUP) },
                    testTag = "open_export_tool"
                )
            }

            // Appearance & Currency Settings
            item { Text("Preferences", style = MaterialTheme.typography.titleMedium) }
            item {
                HisabCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                                FilterChip(
                                    selected = state.themeMode == mode,
                                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Currency", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CurrencyFormatter.supportedCurrencies.forEach { c ->
                                FilterChip(
                                    selected = state.currencyCode == c.code,
                                    onClick = { onUpdateSettings { it.copy(currencyCode = c.code) } },
                                    label = { Text("${c.symbol.trim()} ${c.code}") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                ToolNavCard(
                    icon = Icons.Filled.DashboardCustomize,
                    title = "Customize Dashboard",
                    subtitle = "Choose which cards and graphs appear on Home",
                    onClick = { showCustomizeDashboard = true },
                    testTag = "open_customize_dashboard"
                )
            }

            item {
                ToolNavCard(
                    icon = Icons.Filled.LockReset,
                    title = "Change Password",
                    subtitle = "Update your salted PBKDF2 account password",
                    onClick = { showChangePassword = true },
                    testTag = "open_change_password"
                )
            }

            item {
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }

    if (showEditName) {
        var name by remember { mutableStateOf(state.user?.fullName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditName = false },
            icon = { Icon(Icons.Filled.Person, null) },
            title = { Text("Update Profile Name") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = { if (name.trim().length >= 2) { onUpdateName(name.trim()); showEditName = false } }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditName = false }) { Text("Cancel") } }
        )
    }

    if (showChangePassword) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePassword = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = currentPw, onValueChange = { currentPw = it }, label = { Text("Current Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPw, onValueChange = { newPw = it }, label = { Text("New Password (min 6 chars)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onChangePassword(currentPw, newPw) { ok -> if (ok) showChangePassword = false }
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showChangePassword = false }) { Text("Cancel") } }
        )
    }

    if (showCustomizeDashboard && settings != null) {
        AlertDialog(
            onDismissRequest = { showCustomizeDashboard = false },
            title = { Text("Customize Dashboard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleRow("Summary KPI Cards", settings.showSummaryCards) { v -> onUpdateSettings { it.copy(showSummaryCards = v) } }
                    ToggleRow("Savings Insight Card", settings.showSavingsInsight) { v -> onUpdateSettings { it.copy(showSavingsInsight = v) } }
                    ToggleRow("Monthly Expense Graph", settings.showMonthlyGraph) { v -> onUpdateSettings { it.copy(showMonthlyGraph = v) } }
                    ToggleRow("Last 7 Days Graph", settings.showDailyGraph) { v -> onUpdateSettings { it.copy(showDailyGraph = v) } }
                    ToggleRow("Category Breakdown Chart", settings.showCategorySummary) { v -> onUpdateSettings { it.copy(showCategorySummary = v) } }
                }
            },
            confirmButton = { Button(onClick = { showCustomizeDashboard = false }) { Text("Done") } }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Sign Out?") },
            text = { Text("Your expenses, categories, budgets, and backups remain securely saved on this device for when you sign back in.") },
            confirmButton = {
                Button(
                    onClick = { showLogoutConfirm = false; onLogout() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Sign Out") }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToolNavCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, testTag: String) {
    HisabCard(modifier = Modifier.fillMaxWidth().testTag(testTag), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
