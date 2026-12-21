package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.isPermissionDenied
import com.example.data.firebase.isQuotaExceeded
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseItem
import com.example.data.model.TaskFilter
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.repository.MufakkiratiRepository
import com.example.util.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TasksUiState {
    data object Loading : TasksUiState
    data class Error(val type: DataErrorType) : TasksUiState
    data class Success(
        val allTasks: List<TaskItem>,
        val filteredTasks: List<TaskItem>,
        val searchQuery: String,
        val filter: TaskFilter,
        val totalCount: Int,
        val activeCount: Int,
        val completedCount: Int
    ) : TasksUiState
}

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val total: Double,
    val fraction: Float
)

sealed interface ExpensesUiState {
    data object Loading : ExpensesUiState
    data class Error(val type: DataErrorType) : ExpensesUiState
    data class Success(
        val allExpenses: List<ExpenseItem>,
        val filteredExpenses: List<ExpenseItem>,
        val searchQuery: String,
        val selectedCategory: ExpenseCategory?,
        val todayTotal: Double,
        val monthTotal: Double,
        val breakdown: List<CategoryBreakdown>
    ) : ExpensesUiState
}

enum class DataErrorType {
    GENERIC,
    PERMISSION_DENIED,
    QUOTA_EXCEEDED
}

enum class UiFeedbackEvent {
    TASK_SAVED,
    TASK_DELETED,
    EXPENSE_SAVED,
    EXPENSE_DELETED,
    SAVE_ERROR,
    DELETE_ERROR,
    PERMISSION_ERROR,
    QUOTA_ERROR
}

private sealed interface RawListResult<out T> {
    data class Loaded<T>(val items: List<T>) : RawListResult<T>
    data class Failed(val errorType: DataErrorType) : RawListResult<Nothing>
}

class MainViewModel(
    private val userId: String,
    private val repository: MufakkiratiRepository
) : ViewModel() {

    private val _taskSearch = MutableStateFlow("")
    val taskSearch: StateFlow<String> = _taskSearch.asStateFlow()

    private val _taskFilter = MutableStateFlow(TaskFilter.ALL)
    val taskFilter: StateFlow<TaskFilter> = _taskFilter.asStateFlow()

    private val _expenseSearch = MutableStateFlow("")
    val expenseSearch: StateFlow<String> = _expenseSearch.asStateFlow()

    private val _expenseCategoryFilter = MutableStateFlow<ExpenseCategory?>(null)
    val expenseCategoryFilter: StateFlow<ExpenseCategory?> = _expenseCategoryFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<UiFeedbackEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiFeedbackEvent> = _events.asSharedFlow()

    private val rawTasks = repository.observeTasks(userId)
        .map<List<TaskItem>, RawListResult<TaskItem>> { RawListResult.Loaded(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(RawListResult.Failed(mapErrorType(error)))
        }

    private val rawExpenses = repository.observeExpenses(userId)
        .map<List<ExpenseItem>, RawListResult<ExpenseItem>> { RawListResult.Loaded(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(RawListResult.Failed(mapErrorType(error)))
        }

    val tasksState: StateFlow<TasksUiState> = combine(
        rawTasks,
        _taskSearch,
        _taskFilter
    ) { raw, query, filter ->
        when (raw) {
            is RawListResult.Failed -> TasksUiState.Error(raw.errorType)
            is RawListResult.Loaded -> {
                val sorted = raw.items.sortedWith(
                    compareBy<TaskItem> { it.completed }
                        .thenBy { priorityRank(it.priorityEnum) }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
                val q = query.trim().lowercase()
                val filtered = sorted.filter { task ->
                    val matchesStatus = when (filter) {
                        TaskFilter.ALL -> true
                        TaskFilter.ACTIVE -> !task.completed
                        TaskFilter.COMPLETED -> task.completed
                    }
                    val matchesQuery = q.isEmpty() || task.title.lowercase().contains(q)
                    matchesStatus && matchesQuery
                }
                val doneCount = sorted.count { it.completed }
                TasksUiState.Success(
                    allTasks = sorted,
                    filteredTasks = filtered,
                    searchQuery = query,
                    filter = filter,
                    totalCount = sorted.size,
                    activeCount = sorted.size - doneCount,
                    completedCount = doneCount
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState.Loading
    )

    val expensesState: StateFlow<ExpensesUiState> = combine(
        rawExpenses,
        _expenseSearch,
        _expenseCategoryFilter
    ) { raw, query, selectedCategory ->
        when (raw) {
            is RawListResult.Failed -> ExpensesUiState.Error(raw.errorType)
            is RawListResult.Loaded -> {
                val today = Formatters.todayIso()
                val monthPrefix = Formatters.currentMonthPrefix()
                val sorted = raw.items.sortedWith(
                    compareByDescending<ExpenseItem> { it.date }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
                val todayTotal = sorted
                    .filter { it.date == today }
                    .sumOf { it.amount }
                val monthExpenses = sorted.filter { it.date.startsWith(monthPrefix) }
                val monthTotal = monthExpenses.sumOf { it.amount }
                val breakdown = if (monthTotal > 0.0) {
                    monthExpenses
                        .groupBy { it.categoryEnum }
                        .map { (cat, list) ->
                            val sum = list.sumOf { it.amount }
                            CategoryBreakdown(
                                category = cat,
                                total = sum,
                                fraction = (sum / monthTotal).toFloat().coerceIn(0f, 1f)
                            )
                        }
                        .sortedByDescending { it.total }
                } else {
                    emptyList()
                }
                val q = query.trim().lowercase()
                val filtered = sorted.filter { item ->
                    val matchesCategory = selectedCategory == null || item.categoryEnum == selectedCategory
                    val matchesQuery = q.isEmpty() ||
                        (item.note?.lowercase()?.contains(q) == true) ||
                        item.date.contains(q) ||
                        item.category.lowercase().contains(q) ||
                        matchesArabicCategoryQuery(item.categoryEnum, q)
                    matchesCategory && matchesQuery
                }
                ExpensesUiState.Success(
                    allExpenses = sorted,
                    filteredExpenses = filtered,
                    searchQuery = query,
                    selectedCategory = selectedCategory,
                    todayTotal = todayTotal,
                    monthTotal = monthTotal,
                    breakdown = breakdown
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExpensesUiState.Loading
    )

    fun updateTaskSearch(value: String) {
        _taskSearch.value = value
    }

    fun updateTaskFilter(filter: TaskFilter) {
        _taskFilter.value = filter
    }

    fun updateExpenseSearch(value: String) {
        _expenseSearch.value = value
    }

    fun updateExpenseCategoryFilter(category: ExpenseCategory?) {
        _expenseCategoryFilter.value = category
    }

    fun addTask(title: String, priority: TaskPriority) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addTask(userId, title, priority)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.TASK_SAVED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = false)) }
            )
        }
    }

    fun updateTask(taskId: String, title: String, priority: TaskPriority) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateTask(userId, taskId, title, priority)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.TASK_SAVED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = false)) }
            )
        }
    }

    fun toggleTaskCompleted(task: TaskItem) {
        viewModelScope.launch {
            val result = repository.toggleTaskCompleted(userId, task.id, !task.completed)
            result.onFailure { _events.emit(mapFailureEvent(it, isDelete = false)) }
        }
    }

    fun deleteTask(taskId: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTask(userId, taskId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.TASK_DELETED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = true)) }
            )
        }
    }

    fun addExpense(amount: Double, category: ExpenseCategory, date: String, note: String?) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addExpense(userId, amount, category, date, note)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.EXPENSE_SAVED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = false)) }
            )
        }
    }

    fun updateExpense(
        expenseId: String,
        amount: Double,
        category: ExpenseCategory,
        date: String,
        note: String?
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateExpense(userId, expenseId, amount, category, date, note)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.EXPENSE_SAVED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = false)) }
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteExpense(userId, expenseId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.emit(UiFeedbackEvent.EXPENSE_DELETED) },
                onFailure = { _events.emit(mapFailureEvent(it, isDelete = true)) }
            )
        }
    }

    private fun priorityRank(priority: TaskPriority): Int = when (priority) {
        TaskPriority.HIGH -> 0
        TaskPriority.MEDIUM -> 1
        TaskPriority.LOW -> 2
    }

    private fun matchesArabicCategoryQuery(category: ExpenseCategory, q: String): Boolean {
        val keywords = when (category) {
            ExpenseCategory.FOOD -> listOf("طعام", "مشروبات", "أكل", "غداء", "عشاء", "فطور", "قهوة")
            ExpenseCategory.TRANSPORT -> listOf("مواصلات", "سيارة", "وقود", "بنزين", "تاكسي", "سفر")
            ExpenseCategory.BILLS -> listOf("فواتير", "فاتورة", "كهرباء", "ماء", "إنترنت", "إيجار")
            ExpenseCategory.SHOPPING -> listOf("تسوق", "ملابس", "شراء")
            ExpenseCategory.HEALTH -> listOf("صحة", "دواء", "طبيب", "علاج", "صيدلية")
            ExpenseCategory.ENTERTAINMENT -> listOf("ترفيه", "سينما", "ألعاب", "رحلة")
            ExpenseCategory.OTHER -> listOf("أخرى", "متنوع")
        }
        return keywords.any { it.contains(q) || q.contains(it) }
    }

    private fun mapErrorType(error: Throwable): DataErrorType = when {
        isQuotaExceeded(error) -> DataErrorType.QUOTA_EXCEEDED
        isPermissionDenied(error) -> DataErrorType.PERMISSION_DENIED
        else -> DataErrorType.GENERIC
    }

    private fun mapFailureEvent(error: Throwable, isDelete: Boolean): UiFeedbackEvent = when {
        isQuotaExceeded(error) -> UiFeedbackEvent.QUOTA_ERROR
        isPermissionDenied(error) -> UiFeedbackEvent.PERMISSION_ERROR
        isDelete -> UiFeedbackEvent.DELETE_ERROR
        else -> UiFeedbackEvent.SAVE_ERROR
    }
}
