package com.zenflow.app.ui.majortodo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.zenflow.app.core.util.localDates
import com.zenflow.app.core.util.priorityRank
import com.zenflow.app.data.local.ZenFlowDatabase
import com.zenflow.app.data.local.entity.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class PlannerTask(
    val id: String,
    val title: String,
    val date: String,
    val priority: String,
    val done: Boolean,
    val note: String = "",
    val deadline: String? = null,
    val schedule: String = "once",
    val goal: DailyGoalEntity? = null,
    val todo: MajorTodoEntity? = null,
    val block: TimeBlockEntity? = null
)

@HiltViewModel
class MajorTodoViewModel @Inject constructor(private val db: ZenFlowDatabase) : ViewModel() {
    val groups = combine(
        db.goalDao().observeAllGoals(),
        db.majorTodoDao().observeAllTodos(),
        db.timeBlockDao().observeAll(),
        localDates
    ) { goals, todos, blocks, today ->
        val rows = goals.filter { it.dateIso != today }.map {
            PlannerTask(
                id = it.id,
                title = it.text,
                date = it.dateIso,
                priority = it.priority,
                done = it.completed,
                note = it.note,
                deadline = it.deadlineIso,
                goal = it
            )
        } + todos.map {
            PlannerTask(
                id = it.id,
                title = it.text,
                date = it.dueDateIso,
                priority = it.priority,
                done = it.completed,
                note = it.note,
                deadline = it.dueDateIso.takeIf { d -> d.isNotBlank() },
                schedule = it.schedule,
                todo = it
            )
        } + blocks.filter { it.dateIso != today }.map {
            PlannerTask(
                id = it.id,
                title = it.title,
                date = it.dateIso,
                priority = "medium",
                done = it.completed,
                block = it
            )
        }

        val sorted = rows.sortedWith(
            compareBy<PlannerTask> { it.done }
                .thenBy { priorityRank(it.priority) }
                .thenBy { it.date.isBlank() }
                .thenBy { it.date }
                .thenBy { it.block?.startTime.orEmpty() }
                .thenBy { it.title.lowercase() }
        )

        val bucketOrder = sorted.groupBy { task ->
            when {
                task.done -> "Completed"
                task.schedule != "once" -> "Recurring"
                task.deadline != null && task.deadline < today -> "Overdue"
                task.date.isNotBlank() && task.date < today -> "Overdue"
                task.date.isBlank() -> "Undated"
                else -> task.date
            }
        }

        // Keep sections in intuitive reading order
        val ordered = linkedMapOf<String, List<PlannerTask>>()
        bucketOrder["Overdue"]?.let { ordered["Overdue"] = it }
        bucketOrder["Recurring"]?.let { ordered["Recurring"] = it }
        bucketOrder.keys
            .filter { it !in setOf("Overdue", "Recurring", "Undated", "Completed") }
            .sorted()
            .forEach { ordered[it] = bucketOrder.getValue(it) }
        bucketOrder["Undated"]?.let { ordered["Undated"] = it }
        bucketOrder["Completed"]?.let { ordered["Completed"] = it }
        ordered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun remove(task: PlannerTask) {
        viewModelScope.launch {
            when {
                task.block != null -> db.timeBlockDao().deleteBlockById(task.id)
                task.goal != null -> db.goalDao().deleteGoalById(task.id)
                else -> db.majorTodoDao().deleteTodoById(task.id)
            }
        }
    }

    fun toggleDone(task: PlannerTask, done: Boolean) {
        viewModelScope.launch {
            when {
                task.block != null -> db.timeBlockDao().upsertBlock(task.block.copy(completed = done))
                task.goal != null -> db.goalDao().upsertGoal(task.goal.copy(completed = done))
                task.todo != null -> db.majorTodoDao().upsertTodo(task.todo.copy(completed = done))
            }
        }
    }

    fun saveDraft(old: PlannerTask?, draft: TaskDraft) {
        val id = old?.id ?: UUID.randomUUID().toString()
        val isRecurringOrUndated = draft.mode in setOf("undated", "daily", "weekly", "monthly")
        viewModelScope.launch {
            db.withTransaction {
                if (old?.block != null && draft.startTime == null) db.timeBlockDao().deleteBlockById(id)
                if (old?.goal != null && (draft.startTime != null || isRecurringOrUndated)) db.goalDao().deleteGoalById(id)
                if (old?.todo != null && !isRecurringOrUndated) db.majorTodoDao().deleteTodoById(id)
                when {
                    draft.startTime != null && draft.endTime != null -> db.timeBlockDao().upsertBlock(
                        TimeBlockEntity(
                            id = id,
                            dateIso = draft.dateIso.ifBlank { LocalDate.now().toString() },
                            startTime = draft.startTime,
                            endTime = draft.endTime,
                            title = draft.title,
                            colorHex = old?.block?.colorHex ?: "#405D48",
                            completed = old?.done ?: false
                        )
                    )
                    isRecurringOrUndated -> db.majorTodoDao().upsertTodo(
                        MajorTodoEntity(
                            id = id,
                            text = draft.title,
                            priority = draft.priority,
                            dueDateIso = draft.deadlineIso.orEmpty(),
                            category = old?.todo?.category.orEmpty(),
                            status = old?.todo?.status.orEmpty(),
                            completed = old?.done ?: false,
                            createdAtIso = old?.todo?.createdAtIso ?: LocalDate.now().toString(),
                            note = draft.note,
                            schedule = draft.schedule
                        )
                    )
                    else -> db.goalDao().upsertGoal(
                        DailyGoalEntity(
                            id = id,
                            dateIso = draft.dateIso.ifBlank { LocalDate.now().toString() },
                            text = draft.title,
                            priority = draft.priority,
                            completed = old?.done ?: false,
                            createdAtMillis = old?.goal?.createdAtMillis ?: System.currentTimeMillis(),
                            note = draft.note,
                            deadlineIso = draft.deadlineIso
                        )
                    )
                }
            }
        }
    }
}
