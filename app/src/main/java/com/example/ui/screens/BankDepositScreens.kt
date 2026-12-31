package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BankDeposit
import com.example.model.BankItem
import com.example.model.UserRole
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun BankDashboardScreen(
  state: AppUiState,
  onDeleteDeposit: (String) -> Unit,
) {
  val role = state.currentUser?.role
  val canEdit = role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
  val monthDeposits = remember(state.bankDeposits, state.globalMonth) {
    state.bankDeposits.filter { it.month == state.globalMonth || it.date.startsWith(state.globalMonth) }
  }
  val totalAll = state.bankDeposits.sumOf { it.amount }
  val totalMonth = monthDeposits.sumOf { it.amount }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "This Month",
          value = Formatters.fmtMoney(totalMonth),
          icon = Icons.Rounded.CalendarMonth,
          accent = TealAccent,
          subtitle = "${monthDeposits.size} deps",
          modifier = Modifier.weight(1f),
        )
        KpiCard(
          label = "All Deposits",
          value = Formatters.fmtMoney(totalAll),
          icon = Icons.Rounded.AccountBalance,
          accent = IndigoInfo,
          subtitle = "${state.bankDeposits.size} deps",
          modifier = Modifier.weight(1f),
        )
      }
    }
    item { SectionHeader("Deposit History (${state.bankDeposits.size})", Icons.Rounded.Payments, NavyPrimary) }
    if (state.bankDeposits.isEmpty()) {
      item { EmptyStateCard("No Bank Deposits", "Add deposits from the Deposit tab.") }
    } else {
      items(state.bankDeposits, key = { it.id }) { d ->
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(d.bankName.ifBlank { "Bank" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
              Text("${Formatters.fmtDateDisplay(d.date)} • A/C: ${d.accountNo.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (d.trxNo.isNotBlank() || d.territory.isNotBlank()) {
                Text("Trx: ${d.trxNo.ifBlank { "-" }} • ${d.territory.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Text(Formatters.fmtMoney(d.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldOk)
            if (canEdit) {
              IconButton(onClick = { onDeleteDeposit(d.id) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete deposit", tint = CrimsonErr)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun BankDepositEntryScreen(
  state: AppUiState,
  onSaveDeposit: (BankDeposit) -> Unit,
) {
  val role = state.currentUser?.role
  val canEdit = role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
  if (!canEdit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
      EmptyStateCard("Read-Only Access", "Only Admin (DIC), Power Admin, or System Admin can add bank deposits.")
    }
    return
  }
  val activeBanks = remember(state.banks) { state.banks.filter { it.isActive } }
  var date by remember { mutableStateOf(Formatters.todayIso()) }
  var selectedBankId by remember { mutableStateOf(activeBanks.firstOrNull()?.id.orEmpty()) }
  var trxNo by remember { mutableStateOf("") }
  var amount by remember { mutableStateOf("") }
  var territory by remember { mutableStateOf("") }
  var err by remember { mutableStateOf<String?>(null) }

  val selectedBank = activeBanks.firstOrNull { it.id == selectedBankId } ?: activeBanks.firstOrNull()

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Add Bank Deposit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
          DatePickerField("Deposit Date", date, { date = it })
          if (activeBanks.isEmpty()) {
            Text("Add a bank first from the Banks tab.", color = AmberWarn, style = MaterialTheme.typography.bodySmall)
          } else {
            DropdownField(
              label = "Select Bank",
              selected = selectedBank?.name.orEmpty(),
              options = activeBanks.map { it.name },
              onSelected = { nm -> selectedBankId = activeBanks.firstOrNull { it.name == nm }?.id.orEmpty() },
            )
            if (selectedBank != null) {
              Text("A/C: ${selectedBank.accountNo} • ${selectedBank.branch}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          OutlinedTextField(trxNo, { trxNo = it }, label = { Text("Trx / Slip No") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(amount, { amount = it }, label = { Text("Amount (৳) *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
          OutlinedTextField(territory, { territory = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (!err.isNullOrBlank()) Text(err!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
          Button(
            onClick = {
              val amt = amount.toDoubleOrNull() ?: 0.0
              if (selectedBank == null || amt <= 0.0) {
                err = "Select a bank and enter Amount > 0"
                return@Button
              }
              err = null
              onSaveDeposit(
                BankDeposit(
                  month = date.take(7),
                  date = date,
                  bankId = selectedBank.id,
                  bankName = selectedBank.name,
                  accountNo = selectedBank.accountNo,
                  branch = selectedBank.branch,
                  amount = amt,
                  territory = territory,
                  trxNo = trxNo,
                )
              )
              trxNo = ""; amount = ""; territory = ""
            },
            enabled = !state.isBusy && activeBanks.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) { Text("Save Deposit") }
        }
      }
    }
  }
}

@Composable
fun BankManageScreen(
  state: AppUiState,
  onSaveBank: (BankItem) -> Unit,
  onToggleActive: (BankItem) -> Unit,
  onDeleteBank: (String) -> Unit,
) {
  val role = state.currentUser?.role
  val canEdit = role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
  var editingId by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var accNo by remember { mutableStateOf("") }
  var branch by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (canEdit) {
      item {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (editingId.isBlank()) "Add Bank" else "Edit Bank", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            OutlinedTextField(name, { name = it }, label = { Text("Bank Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(accNo, { accNo = it }, label = { Text("Account No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
              onClick = {
                if (name.isBlank() || accNo.isBlank()) return@Button
                onSaveBank(BankItem(id = editingId, name = name, accountNo = accNo, branch = branch, isActive = true))
                editingId = ""; name = ""; accNo = ""; branch = ""
              },
              enabled = !state.isBusy,
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text(if (editingId.isBlank()) "Add Bank" else "Update Bank") }
          }
        }
      }
    }
    item { SectionHeader("Configured Banks (${state.banks.size})", Icons.Rounded.AccountBalance, NavyPrimary) }
    items(state.banks, key = { it.id }) { b ->
      Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(b.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("A/C: ${b.accountNo} • ${b.branch.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            StatusPill(if (b.isActive) "Active" else "Disabled", if (b.isActive) EmeraldSoft else CrimsonSoft, if (b.isActive) EmeraldOk else CrimsonErr)
          }
          if (canEdit) {
            IconButton(onClick = { editingId = b.id; name = b.name; accNo = b.accountNo; branch = b.branch }) {
              Icon(Icons.Rounded.Edit, contentDescription = "Edit bank", tint = AmberWarn)
            }
            IconButton(onClick = { onToggleActive(b) }) {
              Icon(if (b.isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Toggle bank", tint = if (b.isActive) AmberWarn else EmeraldOk)
            }
            IconButton(onClick = { onDeleteBank(b.id) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete bank", tint = CrimsonErr)
            }
          }
        }
      }
    }
  }
}
