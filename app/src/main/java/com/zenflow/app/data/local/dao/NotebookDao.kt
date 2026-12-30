package com.zenflow.app.data.local.dao

import androidx.room.*
import com.zenflow.app.data.local.entity.MajorTodoEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency

@Serializable
@Entity(tableName = "named_lists")
data class NamedList(@PrimaryKey val name: String)

@Serializable
@Entity(tableName = "money_entries")
data class MoneyEntry(
    @PrimaryKey val id: String,
    val day: String,
    val amount: String,
    val currency: String,
    val income: Boolean,
    val category: String,
    val note: String = ""
) {
    fun valid() = id.isNotBlank() && category.isNotBlank() &&
        runCatching { LocalDate.parse(day).toString() == day }.getOrDefault(false) &&
        moneyValue(amount, currency) != null
}

fun moneyValue(raw: String, currency: String): BigDecimal? {
    val scale = runCatching { Currency.getInstance(currency).defaultFractionDigits }.getOrNull() ?: return null
    if (scale !in 0..4 || !raw.matches(Regex("""[0-9]{1,12}([.][0-9]{1,4})?"""))) return null
    return raw.toBigDecimalOrNull()?.takeIf { it.signum() > 0 && it.scale() <= scale }
}

data class Totals(val income: BigDecimal, val expenses: BigDecimal) {
    val net get() = income - expenses
}

fun monthlyTotals(entries: List<MoneyEntry>) = entries.groupBy { it.currency }.mapValues { (_, rows) ->
    Totals(rows.filter { it.income }.sumOf { it.amount.toBigDecimal() },
        rows.filterNot { it.income }.sumOf { it.amount.toBigDecimal() })
}

@Dao
interface NotebookDao {
    @Query("SELECT * FROM named_lists ORDER BY rowid")
    fun lists(): Flow<List<NamedList>>
    @Query("SELECT * FROM named_lists ORDER BY rowid")
    suspend fun allLists(): List<NamedList>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addList(row: NamedList)
    @Query("DELETE FROM named_lists WHERE name = :name")
    suspend fun removeList(name: String)
    @Query("UPDATE major_todos SET category = :dest WHERE category = :source")
    suspend fun moveList(source: String, dest: String)
    @Query("SELECT * FROM major_todos ORDER BY rowid")
    fun tasks(): Flow<List<MajorTodoEntity>>
    @Query("UPDATE major_todos SET completed = :done WHERE id = :id")
    suspend fun check(id: String, done: Boolean)
    @Query("UPDATE major_todos SET text = :title, category = :name, status = :status, dueDateIso = :deadline, completed = :done WHERE id = :id")
    suspend fun edit(id: String, title: String, name: String, status: String, deadline: String, done: Boolean)
    @Insert suspend fun addTasks(rows: List<MajorTodoEntity>)
    @Query("SELECT * FROM money_entries WHERE day LIKE :prefix || '%' ORDER BY day DESC, rowid DESC")
    fun month(prefix: String): Flow<List<MoneyEntry>>
    @Query("SELECT * FROM money_entries")
    suspend fun allEntries(): List<MoneyEntry>
    @Upsert suspend fun save(entry: MoneyEntry)
    @Query("DELETE FROM money_entries WHERE id = :id")
    suspend fun deleteEntry(id: String)
    @Query("DELETE FROM money_entries")
    suspend fun clearMoney()
    @Query("DELETE FROM named_lists")
    suspend fun clearLists()
}
