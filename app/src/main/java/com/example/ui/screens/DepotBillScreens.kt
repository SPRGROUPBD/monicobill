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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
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
import com.example.model.DepotBillItem
import com.example.model.UserRole
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun DepotOverviewScreen(state: AppUiState) {
  val debit = state.depotBills.filter { it.type != "Credit" }.sumOf { it.amount }
  val credit = state.depotBills.filter { it.type == "Credit" }.sumOf { it.amount }
  val checkedCount = state.depotBills.count { it.checked }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Total Debit",
          value = Formatters.fmtMoney(debit),
          icon = Icons.Rounded.TrendingDown,
          accent = CrimsonErr,
          subtitle = "${state.depotBills.count { it.type != "Credit" }} items",
          modifier = Modifier.weight(1f),
        )
        KpiCard(
          label = "Total Credit",
          value = Formatters.fmtMoney(credit),
          icon = Icons.Rounded.TrendingUp,
          accent = EmeraldOk,
          subtitle = "${state.depotBills.count { it.type == "Credit" }} items",
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Net Balance",
          value = Formatters.fmtMoney(credit - debit),
          icon = Icons.Rounded.AccountBalanceWallet,
          accent = TealAccent,
          subtitle = "${state.depotBills.size} bills",
          modifier = Modifier.weight(1f),
        )
        KpiCard(
          label = "Re-Checked",
          value = "$checkedCount / ${state.depotBills.size}",
          icon = Icons.Rounded.CheckCircle,
          accent = NavyPrimary,
          subtitle = "${state.depotCategories.size} categories",
          modifier = Modifier.weight(1f),
        )
      }
    }
    item { SectionHeader("Categories (${state.depotCategories.size})", Icons.Rounded.Category, NavyPrimary) }
    items(state.depotCategories, key = { it.id }) { c ->
      val catTotal = state.depotBills.filter { it.category == c.name }.sumOf { it.amount }
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
          Text(Formatters.fmtMoney(catTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
        }
      }
    }
  }
}

@Composable
fun DepotBillsScreen(
  state: AppUiState,
  onSaveBill: (DepotBillItem) -> Unit,
  onToggleCheck: (DepotBillItem) -> Unit,
  onDeleteBill: (String) -> Unit,
) {
  val role = state.currentUser?.role
  val isDic = role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
  val isRsm = role == UserRole.SUPERADMIN || role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN

  var editingId by remember { mutableStateOf("") }
  var month by remember { mutableStateOf(Formatters.currentMonthIso()) }
  var category by remember { mutableStateOf(state.depotCategories.firstOrNull()?.name.orEmpty()) }
  var particular by remember { mutableStateOf("") }
  var qty by remember { mutableStateOf("1") }
  var ref by remember { mutableStateOf("") }
  var type by remember { mutableStateOf("Debit") }
  var amount by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (isDic) {
      item {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (editingId.isBlank()) "Add Depot Bill" else "Edit Depot Bill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(month, { month = it }, label = { Text("Month (YYYY-MM)") }, singleLine = true, modifier = Modifier.weight(1f))
              DropdownField("Type", type, listOf("Debit", "Credit"), { type = it }, Modifier.weight(0.9f))
            }
            if (state.depotCategories.isNotEmpty()) {
              DropdownField("Category", category, state.depotCategories.map { it.name }, { category = it })
            } else {
              OutlinedTextField(category, { category = it }, label = { Text("Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(particular, { particular = it }, label = { Text("Particular *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(qty, { qty = it }, label = { Text("Qty") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.6f))
              OutlinedTextField(amount, { amount = it }, label = { Text("Amount *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
            OutlinedTextField(ref, { ref = it }, label = { Text("Ref / Voucher No") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
              onClick = {
                val amt = amount.toDoubleOrNull() ?: return@Button
                if (category.isBlank() || particular.isBlank()) return@Button
                onSaveBill(DepotBillItem(id = editingId, month = month, category = category, particular = particular, qty = qty.toIntOrNull()?.coerceAtLeast(1) ?: 1, ref = ref, type = type, amount = amt))
                editingId = ""; particular = ""; qty = "1"; ref = ""; amount = ""
              },
              enabled = !state.isBusy,
              colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text(if (editingId.isBlank()) "Save Depot Bill" else "Update Depot Bill") }
          }
        }
      }
    }

    item { SectionHeader("Depot Bills (${state.depotBills.size})", Icons.Rounded.ReceiptLong, NavyPrimary) }
    if (state.depotBills.isEmpty()) {
      item { EmptyStateCard("No Depot Bills", "Saved depot bills will appear here.") }
    } else {
      items(state.depotBills, key = { it.id }) { b ->
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(b.particular, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${b.month} • ${b.category} • Qty ${b.qty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.height(4.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(b.type, if (b.type == "Credit") EmeraldSoft else AmberSoft, if (b.type == "Credit") EmeraldOk else AmberWarn)
                if (b.checked) StatusPill("Checked", EmeraldSoft, EmeraldOk)
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(Formatters.fmtMoney(b.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
              Row {
                if (isRsm) {
                  IconButton(onClick = { onToggleCheck(b) }) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Toggle check", tint = if (b.checked) EmeraldOk else MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
                if (isDic) {
                  IconButton(onClick = {
                    editingId = b.id; month = b.month; category = b.category; particular = b.particular
                    qty = b.qty.toString(); ref = b.ref; type = b.type; amount = b.amount.toString()
                  }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit depot bill", tint = AmberWarn) }
                  IconButton(onClick = { onDeleteBill(b.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete depot bill", tint = CrimsonErr) }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DepotParticularsScreen(
  state: AppUiState,
  onSaveParticular: (String, String) -> Unit,
  onDeleteParticular: (String) -> Unit,
) {
  val role = state.currentUser?.role
  val isDic = role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
  var name by remember { mutableStateOf("") }
  var cat by remember { mutableStateOf(state.depotCategories.firstOrNull()?.name.orEmpty()) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (isDic) {
      item {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Add Particular", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            OutlinedTextField(name, { name = it }, label = { Text("Particular Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (state.depotCategories.isNotEmpty()) {
              DropdownField("Category", cat, state.depotCategories.map { it.name }, { cat = it })
            } else {
              OutlinedTextField(cat, { cat = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Button(
              onClick = { if (name.isNotBlank()) { onSaveParticular(name, cat); name = "" } },
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Add Particular") }
          }
        }
      }
    }
    item { SectionHeader("Particulars (${state.depotParticulars.size})", Icons.Rounded.Category, TealAccent) }
    items(state.depotParticulars, key = { it.id }) { p ->
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (p.category.isNotBlank()) Text(p.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          if (isDic) {
            IconButton(onClick = { onDeleteParticular(p.id) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete particular", tint = CrimsonErr)
            }
          }
        }
      }
    }
  }
}
