package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MufakkiratiRepository(
    private val db: FirebaseFirestore
) {
    private fun tasksCollection(userId: String) =
        db.collection("users").document(userId).collection("tasks")

    private fun expensesCollection(userId: String) =
        db.collection("users").document(userId).collection("expenses")

    fun observeTasks(userId: String): Flow<List<TaskItem>> {
        val path = "users/$userId/tasks"
        return tasksCollection(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TaskItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeExpenses(userId: String): Flow<List<ExpenseItem>> {
        val path = "users/$userId/expenses"
        return expensesCollection(userId)
            .orderBy("date", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ExpenseItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun addTask(
        userId: String,
        title: String,
        priority: TaskPriority
    ): Result<Unit> {
        val trimmed = title.trim()
        val docRef = tasksCollection(userId).document()
        val path = "users/$userId/tasks/${docRef.id}"
        return try {
            val payload = mapOf(
                "userId" to userId,
                "title" to trimmed,
                "priority" to priority.wireValue,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        priority: TaskPriority
    ): Result<Unit> {
        val trimmed = title.trim()
        val path = "users/$userId/tasks/$taskId"
        return try {
            val payload = mapOf(
                "title" to trimmed,
                "priority" to priority.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tasksCollection(userId).document(taskId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        userId: String,
        taskId: String,
        completed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            tasksCollection(userId).document(taskId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(
        userId: String,
        taskId: String
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            tasksCollection(userId).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        userId: String,
        amount: Double,
        category: ExpenseCategory,
        date: String,
        note: String?
    ): Result<Unit> {
        val docRef = expensesCollection(userId).document()
        val path = "users/$userId/expenses/${docRef.id}"
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        return try {
            val payload = mapOf(
                "userId" to userId,
                "amount" to amount,
                "category" to category.wireValue,
                "date" to date,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        amount: Double,
        category: ExpenseCategory,
        date: String,
        note: String?
    ): Result<Unit> {
        val path = "users/$userId/expenses/$expenseId"
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        return try {
            val updates = mutableMapOf<String, Any>(
                "amount" to amount,
                "category" to category.wireValue,
                "date" to date,
                "note" to (cleanNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            expensesCollection(userId).document(expenseId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(
        userId: String,
        expenseId: String
    ): Result<Unit> {
        val path = "users/$userId/expenses/$expenseId"
        return try {
            expensesCollection(userId).document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
