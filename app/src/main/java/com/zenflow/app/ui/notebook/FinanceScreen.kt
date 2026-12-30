package com.zenflow.app.ui.notebook

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.data.local.dao.*
import com.zenflow.app.ui.theme.NotebookCard
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import java.util.UUID

@Composable
fun FinanceScreen(vm: NotebookModel = hiltViewModel()) {
    var selected by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(selected)
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var preferred by rememberSaveable {
        mutableStateOf(runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrDefault(""))
    }
    key(selected) {
        val entries by remember(selected) { vm.month(selected) }.collectAsStateWithLifecycle(emptyList())
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ selected = month.minusMonths(1).toString() }) { Text("Prev") }
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium)
                    TextButton({ selected = month.plusMonths(1).toString() }) { Text("Next") }
                }
            }
            item {
                Button({ editor = "" }, Modifier.fillMaxWidth()) { Text("+ Add transaction") }
            }
            if (entries.isEmpty()) item { Text("Add an expense or income to see this month’s totals.") }
            monthlyTotals(entries).forEach { (currency, totals) ->
                item {
                    NotebookCard(Modifier.fillMaxWidth()) {
                        Text("Net this month · $currency ${totals.net.toPlainString()}", style = MaterialTheme.typography.titleLarge)
                        Text("Income   ${totals.income.toPlainString()}")
                        Text("Expenses   ${totals.expenses.toPlainString()}")
                    }
                }
            }
            items(entries, key = { it.id }) { row ->
                NotebookCard(Modifier.fillMaxWidth(), onClick = { editor = row.id }) {
                    Text(row.category, style = MaterialTheme.typography.titleMedium)
                    Text((if (row.income) "+ " else "− ") + row.currency + " " + row.amount + " · " + row.day)
                    if (row.note.isNotBlank()) Text(row.note)
                }
            }
        }
        val original = entries.find { it.id == editor }
        if (editor == "" || original != null) {
            key(editor) {
                TransactionEditor(original, month, entries.firstOrNull()?.currency ?: preferred,
                    close = { editor = null },
                    remove = { vm.delete(it); editor = null },
                    save = {
                        vm.save(it)
                        preferred = it.currency
                        editor = null
                        selected = it.day.take(7)
                    })
            }
        }
    }
}

@Composable
private fun TransactionEditor(
    original: MoneyEntry?, month: YearMonth, defaultCurrency: String, close: () -> Unit,
    remove: (MoneyEntry) -> Unit, save: (MoneyEntry) -> Unit
) {
    var income by rememberSaveable { mutableStateOf(original?.income ?: false) }
    var amount by rememberSaveable { mutableStateOf(original?.amount.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(original?.currency ?: defaultCurrency) }
    var category by rememberSaveable { mutableStateOf(original?.category.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(original?.note.orEmpty()) }
    var date by rememberSaveable {
        mutableStateOf(original?.day ?: (if (month == YearMonth.now()) LocalDate.now() else month.atDay(1)).toString())
    }
    var deleting by remember { mutableStateOf(false) }
    val value = moneyValue(amount.trim().replace(',', '.'), currency)
    AlertDialog(onDismissRequest = close,
        title = { Text(if (deleting) "Delete transaction?" else if (original == null) "Add transaction" else "Edit transaction") },
        text = {
            if (deleting) Text("$category · $currency $amount") else Column(
                Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!income, { income = false }, { Text("Expense") })
                    FilterChip(income, { income = true }, { Text("Income") })
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) },
                    label = { Text("Currency code") }, placeholder = { Text("INR, USD, EUR…") }, singleLine = true)
                if (amount.isNotBlank() && value == null) Text("Use a positive amount without thousands separators and a valid currency code.")
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                DateButton(date) { date = it }
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") })
                if (original != null) TextButton({ deleting = true }) { Text("Delete transaction") }
            }
        }, confirmButton = {
            Button({
                if (deleting && original != null) remove(original)
                else if (value != null) save(MoneyEntry(original?.id ?: UUID.randomUUID().toString(),
                    date, value.toPlainString(), currency, income, category.trim(), note.trim()))
            }, enabled = deleting || (value != null && category.isNotBlank())) { Text(if (deleting) "Delete" else "Save") }
        }, dismissButton = { TextButton(close) { Text("Cancel") } })
}
