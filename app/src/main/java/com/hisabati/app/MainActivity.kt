package com.hisabati.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.get(this).transactionDao()
        setContent {
            val vm: AccountsViewModel = viewModel(factory = AccountsViewModel.Factory(dao))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Surface(Modifier.fillMaxSize()) { AccountsScreen(vm) }
                }
            }
        }
    }
}

class AccountsViewModel(private val dao: TransactionDao) : ViewModel() {
    val entries = dao.observeAll()
    val balance = dao.observeBalance()
    val income = dao.observeIncome()
    val expense = dao.observeExpense()

    fun add(title: String, amount: Double, type: String) {
        if (title.isBlank() || amount <= 0.0) return
        viewModelScope.launch { dao.insert(Transaction(title = title.trim(), amount = amount, type = type)) }
    }

    class Factory(private val dao: TransactionDao) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AccountsViewModel(dao) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(vm: AccountsViewModel) {
    val entries by vm.entries.collectAsStateWithLifecycle(initialValue = emptyList())
    val balance by vm.balance.collectAsStateWithLifecycle(initialValue = 0.0)
    val income by vm.income.collectAsStateWithLifecycle(initialValue = 0.0)
    val expense by vm.expense.collectAsStateWithLifecycle(initialValue = 0.0)
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("INCOME") }
    val fmt = remember { NumberFormat.getNumberInstance(Locale("ar")) }

    Scaffold(topBar = { TopAppBar(title = { Text("حساباتي") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("الرصيد الحالي", style = MaterialTheme.typography.titleMedium)
                        Text(fmt.format(balance) + " ", style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الإيرادات: " + fmt.format(income))
                            Text("المصروفات: " + fmt.format(expense))
                        }
                    }
                }
            }
            item { Text("إضافة حركة مالية", style = MaterialTheme.typography.titleLarge) }
            item {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("البيان") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            item {
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = type == "INCOME", onClick = { type = "INCOME" }, label = { Text("إيراد") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE" }, label = { Text("مصروف") })
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        vm.add(title, amount.toDoubleOrNull() ?: 0.0, type)
                        title = ""; amount = ""
                    }, enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("حفظ")
                    }
                }
            }
            item { Text("آخر الحركات", style = MaterialTheme.typography.titleLarge) }
            if (entries.isEmpty()) item { Text("لا توجد حركات بعد. أضف أول إيراد أو مصروف.") }
            items(entries, key = { it.id }) { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium)
                            Text(if (entry.type == "INCOME") "إيراد" else "مصروف", style = MaterialTheme.typography.bodySmall)
                        }
                        Text((if (entry.type == "INCOME") "+" else "−") + fmt.format(entry.amount))
                    }
                }
            }
        }
    }
}
