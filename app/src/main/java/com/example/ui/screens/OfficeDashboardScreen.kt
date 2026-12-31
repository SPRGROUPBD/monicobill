package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppTab
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CyanIou
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

private data class OfficeRecentItem(
  val id: String,
  val type: String,
  val badgeBg: Color,
  val badgeFg: Color,
  val name: String,
  val meta: String,
  val amount: Double,
  val timestamp: Long,
  val targetTab: AppTab,
)

@Composable
fun OfficeDashboardScreen(
  state: AppUiState,
  onNavigate: (AppTab) -> Unit,
) {
  val curMonth = Formatters.currentMonthIso()

  val lunchTotal = remember(state.lunchBills) { state.lunchBills.sumOf { it.amount } }
  val cleanTotal = remember(state.cleaningBills) { state.cleaningBills.sumOf { it.amount } }
  val dinnerTotal = remember(state.dinnerBills) { state.dinnerBills.sumOf { it.total } }
  val hsabTotal = remember(state.hsabBills) { state.hsabBills.sumOf { it.total } }

  val lunchMonthCount = remember(state.lunchBills, curMonth) {
    state.lunchBills.count { Formatters.isDateInMonth(it.date, curMonth) || it.month.equals(Formatters.fmtMonthFromYm(curMonth), ignoreCase = true) }
  }
  val cleanMonthCount = remember(state.cleaningBills, curMonth) {
    state.cleaningBills.count { Formatters.isDateInMonth(it.date, curMonth) }
  }
  val dinnerMonthCount = remember(state.dinnerBills, curMonth) {
    state.dinnerBills.count { Formatters.isDateInMonth(it.date, curMonth) }
  }
  val hsabMonthCount = remember(state.hsabBills, curMonth) {
    state.hsabBills.count { Formatters.isDateInMonth(it.date, curMonth) }
  }

  val recent = remember(state.lunchBills, state.cleaningBills, state.dinnerBills, state.hsabBills) {
    buildList {
      state.lunchBills.forEach {
        add(
          OfficeRecentItem(
            id = "L_${it.id}",
            type = "Lunch",
            badgeBg = EmeraldSoft,
            badgeFg = EmeraldOk,
            name = it.name,
            meta = "${it.month} • ${it.working} working days",
            amount = it.amount,
            timestamp = it.timestamp,
            targetTab = AppTab.OFFICE_LUNCH,
          ),
        )
      }
      state.cleaningBills.forEach {
        add(
          OfficeRecentItem(
            id = "C_${it.id}",
            type = "Cleaning",
            badgeBg = IndigoSoft,
            badgeFg = IndigoInfo,
            name = it.name,
            meta = "${it.billNo} • ${Formatters.fmtDateDisplay(it.date)}",
            amount = it.amount,
            timestamp = it.timestamp,
            targetTab = AppTab.OFFICE_CLEANING,
          ),
        )
      }
      state.dinnerBills.forEach {
        add(
          OfficeRecentItem(
            id = "D_${it.id}",
            type = "Dinner",
            badgeBg = AmberSoft,
            badgeFg = AmberWarn,
            name = it.name,
            meta = "${it.location.ifBlank { "Kushtia" }} • ${Formatters.fmtDateDisplay(it.date)}",
            amount = it.total,
            timestamp = it.timestamp,
            targetTab = AppTab.OFFICE_DINNER,
          ),
        )
      }
      state.hsabBills.forEach {
        add(
          OfficeRecentItem(
            id = "H_${it.id}",
            type = "HSAB",
            badgeBg = CyanIou.copy(alpha = 0.14f),
            badgeFg = CyanIou,
            name = it.name,
            meta = "${it.billNo} • ${it.rows.size} holiday duty row(s)",
            amount = it.total,
            timestamp = it.timestamp,
            targetTab = AppTab.OFFICE_HSAB,
          ),
        )
      }
    }.sortedByDescending { it.timestamp }.take(25)
  }

  val grandTotal = lunchTotal + cleanTotal + dinnerTotal + hsabTotal

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("office_dashboard_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavyPrimary,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            "Office Bills Suite — ${state.activeCompany.name} • ${state.activeDepot.name} Depot",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            "Total Recorded Spend: ৳ ${Formatters.fmtMoney(grandTotal)}",
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            "${state.lunchBills.size + state.cleaningBills.size + state.dinnerBills.size + state.hsabBills.size} total vouchers across Lunch, Cleaning, Dinner & HSAB",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.82f),
          )
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Lunch Bills (${state.lunchBills.size})",
          value = "৳${Formatters.fmtWhole(lunchTotal)}",
          subtitle = "$lunchMonthCount this month",
          icon = Icons.Rounded.Restaurant,
          accent = TealAccent,
          modifier = Modifier.weight(1f).clickable { onNavigate(AppTab.OFFICE_LUNCH) }.testTag("kpi_lunch"),
        )
        KpiCard(
          label = "Cleaning (${state.cleaningBills.size})",
          value = "৳${Formatters.fmtWhole(cleanTotal)}",
          subtitle = "$cleanMonthCount this month",
          icon = Icons.Rounded.CleaningServices,
          accent = IndigoInfo,
          modifier = Modifier.weight(1f).clickable { onNavigate(AppTab.OFFICE_CLEANING) }.testTag("kpi_cleaning"),
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Dinner Bills (${state.dinnerBills.size})",
          value = "৳${Formatters.fmtWhole(dinnerTotal)}",
          subtitle = "$dinnerMonthCount this month",
          icon = Icons.Rounded.DinnerDining,
          accent = AmberWarn,
          modifier = Modifier.weight(1f).clickable { onNavigate(AppTab.OFFICE_DINNER) }.testTag("kpi_dinner"),
        )
        KpiCard(
          label = "Holiday Duty (${state.hsabBills.size})",
          value = "৳${Formatters.fmtWhole(hsabTotal)}",
          subtitle = "$hsabMonthCount this month",
          icon = Icons.Rounded.EventAvailable,
          accent = CyanIou,
          modifier = Modifier.weight(1f).clickable { onNavigate(AppTab.OFFICE_HSAB) }.testTag("kpi_hsab"),
        )
      }
    }

    item {
      SectionHeader("Recent Office Bills (${recent.size})", Icons.Rounded.History, NavyPrimary)
    }

    if (recent.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No Office Bills Yet",
          subtitle = "Use Lunch, Cleaning, Dinner, or HSAB tabs to record bills.",
        )
      }
    } else {
      items(recent, key = { it.id }) { item ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigate(item.targetTab) },
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatusPill(item.type, item.badgeBg, item.badgeFg)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                item.name.ifBlank { "Unnamed" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                item.meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              "৳${Formatters.fmtMoney(item.amount)}",
              style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
              fontWeight = FontWeight.Bold,
              color = NavyPrimary,
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
