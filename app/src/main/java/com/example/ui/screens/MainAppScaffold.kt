package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.ExpenseItem
import com.example.data.model.TaskItem
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiFeedbackEvent
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(
    user: FirebaseUser,
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val context = LocalContext.current
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.TASKS) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var deletingTask by remember { mutableStateOf<TaskItem?>(null) }

    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseItem?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseItem?>(null) }

    var showAccountMenu by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val msgRes = when (event) {
                UiFeedbackEvent.TASK_SAVED -> R.string.tasks_saved_msg
                UiFeedbackEvent.TASK_DELETED -> R.string.tasks_deleted_msg
                UiFeedbackEvent.EXPENSE_SAVED -> R.string.expenses_saved_msg
                UiFeedbackEvent.EXPENSE_DELETED -> R.string.expenses_deleted_msg
                UiFeedbackEvent.SAVE_ERROR -> R.string.error_save_data
                UiFeedbackEvent.DELETE_ERROR -> R.string.error_delete_data
                UiFeedbackEvent.PERMISSION_ERROR -> R.string.error_permission_denied
                UiFeedbackEvent.QUOTA_ERROR -> R.string.error_quota_exceeded
            }
            if (event == UiFeedbackEvent.TASK_SAVED) {
                showTaskSheet = false
                editingTask = null
            } else if (event == UiFeedbackEvent.EXPENSE_SAVED) {
                showExpenseSheet = false
                editingExpense = null
            }
            snackbarHostState.showSnackbar(context.getString(msgRes))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = stringResource(R.string.theme_toggle_cd)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showAccountMenu = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = stringResource(R.string.account_menu_cd)
                                )
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                val displayLabel = user.displayName?.takeIf { it.isNotBlank() }
                                    ?: user.email.orEmpty()
                                if (displayLabel.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = displayLabel,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        },
                                        onClick = { showAccountMenu = false },
                                        enabled = false
                                    )
                                }
                                if (!user.email.isNullOrBlank() && user.email != displayLabel) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = user.email.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        onClick = { showAccountMenu = false },
                                        enabled = false
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.auth_sign_out)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        showSignOutDialog = true
                                    },
                                    modifier = Modifier.testTag("sign_out_menu_item")
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val icon = when (tab) {
                                AppTab.TASKS -> if (selected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle
                                AppTab.EXPENSES -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        when (currentTab) {
                            AppTab.TASKS -> {
                                editingTask = null
                                showTaskSheet = true
                            }
                            AppTab.EXPENSES -> {
                                editingExpense = null
                                showExpenseSheet = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = {
                        Text(
                            stringResource(
                                if (currentTab == AppTab.TASKS) R.string.tasks_add else R.string.expenses_add
                            )
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag(
                        if (currentTab == AppTab.TASKS) "add_task_fab" else "add_expense_fab"
                    )
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(modifier = Modifier.padding(top = 12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val icon = when (tab) {
                                AppTab.TASKS -> if (selected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle
                                AppTab.EXPENSES -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    when (currentTab) {
                        AppTab.TASKS -> {
                            TasksScreen(
                                state = tasksState,
                                onSearchChange = viewModel::updateTaskSearch,
                                onFilterChange = viewModel::updateTaskFilter,
                                onToggleComplete = viewModel::toggleTaskCompleted,
                                onEditTask = {
                                    editingTask = it
                                    showTaskSheet = true
                                },
                                onDeleteTask = { deletingTask = it },
                                modifier = contentModifier
                            )
                        }
                        AppTab.EXPENSES -> {
                            ExpensesScreen(
                                state = expensesState,
                                onSearchChange = viewModel::updateExpenseSearch,
                                onCategoryFilterChange = viewModel::updateExpenseCategoryFilter,
                                onEditExpense = {
                                    editingExpense = it
                                    showExpenseSheet = true
                                },
                                onDeleteExpense = { deletingExpense = it },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTaskSheet) {
        TaskEditorSheet(
            editingTask = editingTask,
            isBusy = isBusy,
            onDismiss = {
                showTaskSheet = false
                editingTask = null
            },
            onSave = { title, priority ->
                val current = editingTask
                if (current == null) {
                    viewModel.addTask(title, priority)
                } else {
                    viewModel.updateTask(current.id, title, priority)
                }
            }
        )
    }

    if (showExpenseSheet) {
        ExpenseEditorSheet(
            editingExpense = editingExpense,
            isBusy = isBusy,
            onDismiss = {
                showExpenseSheet = false
                editingExpense = null
            },
            onSave = { amount, category, date, note ->
                val current = editingExpense
                if (current == null) {
                    viewModel.addExpense(amount, category, date, note)
                } else {
                    viewModel.updateExpense(current.id, amount, category, date, note)
                }
            }
        )
    }

    deletingTask?.let { task ->
        ConfirmDeleteDialog(
            titleRes = R.string.tasks_delete_title,
            bodyRes = R.string.tasks_delete_body,
            onDismiss = { deletingTask = null },
            onConfirm = {
                viewModel.deleteTask(task.id)
                deletingTask = null
            }
        )
    }

    deletingExpense?.let { expense ->
        ConfirmDeleteDialog(
            titleRes = R.string.expenses_delete_title,
            bodyRes = R.string.expenses_delete_body,
            onDismiss = { deletingExpense = null },
            onConfirm = {
                viewModel.deleteExpense(expense.id)
                deletingExpense = null
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.auth_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.auth_sign_out_confirm_body)) },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOutClick()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(stringResource(R.string.auth_sign_out))
                }
            }
        )
    }
}
