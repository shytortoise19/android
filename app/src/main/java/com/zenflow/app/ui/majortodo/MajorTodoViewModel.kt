package com.zenflow.app.ui.majortodo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.zenflow.app.core.util.localDates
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
    val goal: DailyGoalEntity? = null,
    val todo: MajorTodoEntity? = null,
    val block: TimeBlockEntity? = null
)

@HiltViewModel
class MajorTodoViewModel @Inject constructor(private val db: ZenFlowDatabase) : ViewModel() {
    val groups = combine(db.goalDao().observeAllGoals(), db.majorTodoDao().observeAllTodos(),
        db.timeBlockDao().observeAll(), localDates) { goals, todos, blocks, today ->
        val rows = goals.filter { it.dateIso != today }.map {
            PlannerTask(it.id, it.text, it.dateIso, it.priority, it.completed, goal = it)
        } + todos.map {
            PlannerTask(it.id, it.text, it.dueDateIso, it.priority, it.completed, todo = it)
        } + blocks.filter { it.dateIso != today }.map {
            PlannerTask(it.id, it.title, it.dateIso, "medium", it.completed, block = it)
        }
        rows.sortedWith(compareBy<PlannerTask> { it.date.isBlank() }.thenBy { it.date }.thenBy { it.block?.startTime })
            .groupBy {
                when {
                    it.done -> "Completed"
                    it.date.isBlank() -> "Undated"
                    it.date < today -> "Overdue"
                    else -> it.date
                }
            }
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

    fun save(old: PlannerTask?, title: String, date: String, priority: String, done: Boolean,
             start: String? = null, end: String? = null) {
        val id = old?.id ?: UUID.randomUUID().toString()
        viewModelScope.launch {
            db.withTransaction {
                if (old?.block != null && start == null) db.timeBlockDao().deleteBlockById(id)
                if (old?.goal != null && (start != null || date.isEmpty())) db.goalDao().deleteGoalById(id)
                if (old?.todo != null && date.isNotEmpty()) db.majorTodoDao().deleteTodoById(id)
                when {
                    start != null && end != null -> db.timeBlockDao().upsertBlock(
                        TimeBlockEntity(id, date, start, end, title, old?.block?.colorHex ?: "#405D48", done))
                    date.isNotEmpty() -> db.goalDao().upsertGoal(
                        DailyGoalEntity(id, date, title, priority, done, old?.goal?.createdAtMillis ?: System.currentTimeMillis()))
                    else -> db.majorTodoDao().upsertTodo(MajorTodoEntity(id, title, priority, "", "",
                        done, old?.todo?.createdAtIso ?: LocalDate.now().toString()))
                }
            }
        }
    }
}
