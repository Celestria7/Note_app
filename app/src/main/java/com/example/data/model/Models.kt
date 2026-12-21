package com.example.data.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppTab(@StringRes val labelRes: Int) {
    TASKS(R.string.nav_tasks),
    EXPENSES(R.string.nav_expenses)
}

enum class TaskFilter(@StringRes val labelRes: Int) {
    ALL(R.string.tasks_filter_all),
    ACTIVE(R.string.tasks_filter_active),
    COMPLETED(R.string.tasks_filter_completed)
}

enum class TaskPriority(val wireValue: String, @StringRes val labelRes: Int) {
    HIGH("HIGH", R.string.priority_high),
    MEDIUM("MEDIUM", R.string.priority_medium),
    LOW("LOW", R.string.priority_low);

    companion object {
        fun fromWire(value: String?): TaskPriority =
            entries.firstOrNull { it.wireValue == value } ?: MEDIUM
    }
}

enum class ExpenseCategory(val wireValue: String, @StringRes val labelRes: Int) {
    FOOD("food", R.string.cat_food),
    TRANSPORT("transport", R.string.cat_transport),
    BILLS("bills", R.string.cat_bills),
    SHOPPING("shopping", R.string.cat_shopping),
    HEALTH("health", R.string.cat_health),
    ENTERTAINMENT("entertainment", R.string.cat_entertainment),
    OTHER("other", R.string.cat_other);

    companion object {
        fun fromWire(value: String?): ExpenseCategory =
            entries.firstOrNull { it.wireValue == value } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val priority: String = TaskPriority.MEDIUM.wireValue,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: TaskPriority get() = TaskPriority.fromWire(priority)
}

@Keep
@IgnoreExtraProperties
data class ExpenseItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val category: String = ExpenseCategory.OTHER.wireValue,
    val date: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.fromWire(category)
}
