package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.IouItem
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthFilterBar
import com.example.ui.components.RolePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanIou
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun DeliveryDashboardScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onStartBillFromIou: (IouItem) -> Unit,
) {
  val user = state.currentUser ?: return
  val month = state.globalMonth
  val monthBills = state.bills.filter { it.status != "draft" && Formatters.isDateInMonth(it.effectiveDate, month) }
  val monthIous = state.ious.filter { Formatters.isDateInMonth(it.date, month) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      MonthFilterBar(monthYm = month, onMonthChange = onMonthChange)
    }

    if (user.role == UserRole.USER) {
      val myBills = monthBills.filter { it.daName == user.name }
      val myReqIous = monthIous.filter { it.daName == user.name && !it.isNoBill }
      val activeIous = myReqIous.filter { it.status != "used" }
      val usedIous = myReqIous.filter { it.status == "used" }

      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary, TealAccent)))
              .padding(18.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              UserAvatar(user.name, user.photoUrl, size = 56.dp)
              Column {
                Text("Welcome, ${user.name}", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text("${user.depot} Depot • ${Formatters.fmtDateDisplay(Formatters.todayIso())}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(4.dp))
                RolePill(user.role)
              }
            }
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          KpiCard("Total IOUs", "${myReqIous.size}", Icons.Rounded.Payments, CyanIou, Modifier.weight(1f))
          KpiCard("Total Bills", "${myBills.size}", Icons.Rounded.Description, IndigoInfo, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          KpiCard("Pending", "${myBills.count { it.status == "red" }}", Icons.Rounded.HourglassTop, CrimsonErr, Modifier.weight(1f))
          KpiCard("Checked", "${myBills.count { it.status == "orange" }}", Icons.Rounded.RateReview, AmberWarn, Modifier.weight(1f))
          KpiCard("Approved", "${myBills.count { it.status == "green" }}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
        }
      }

      item { SectionHeader("My Active IOUs (Tap to Create Bill)", Icons.Rounded.AccountBalanceWallet, NavyPrimary) }
      if (activeIous.isEmpty()) {
        item { EmptyStateCard("No Active IOUs", "No bill-required IOUs waiting for ${Formatters.fmtMonthLabel(month)}") }
      } else {
        items(activeIous, key = { it.id }) { iou ->
          val ageDays = Formatters.daysAgo(iou.date)
          val ageColor = if (ageDays > 3) CrimsonErr else if (ageDays > 1) AmberWarn else EmeraldOk
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onStartBillFromIou(iou) },
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  StatusPill(iou.type, IndigoSoftColor, IndigoInfo)
                  StatusPill("${ageDays}d", ageColor.copy(alpha = 0.14f), ageColor)
                }
                Spacer(Modifier.height(4.dp))
                Text(iou.territory.ifBlank { "Route N/A" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(Formatters.fmtDateDisplay(iou.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("৳${Formatters.fmtMoney(iou.taka)}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = CrimsonErr, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text("Create Bill", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                  Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }
      }

      item { SectionHeader("Used IOUs (${usedIous.size})", Icons.Rounded.Archive, MaterialTheme.colorScheme.onSurfaceVariant) }
      if (usedIous.isEmpty()) {
        item { EmptyStateCard("No Used IOUs", "Completed IOUs for this period will appear here") }
      } else {
        items(usedIous.take(15), key = { "used_${it.id}" }) { iou ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(iou.territory.ifBlank { "N/A" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${Formatters.fmtDateDisplay(iou.date)} • ${iou.type}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("৳${Formatters.fmtMoney(iou.taka)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.SemiBold)
                StatusPill("Used", EmeraldSoft, EmeraldOk)
              }
            }
          }
        }
      }
    } else {
      // ADMIN / SUPERADMIN DASHBOARD
      val reqIous = monthIous.filter { it.isBillRequired }
      val pendingBills = monthBills.filter { it.status == "red" }
      val checkedBills = monthBills.filter { it.status == "orange" }
      val approvedBills = monthBills.filter { it.status == "green" }
      val unbilledIous = reqIous.filter { it.status != "used" }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          KpiCard("Bill Req IOUs", "${reqIous.size}", Icons.Rounded.ReceiptLong, CyanIou, Modifier.weight(1f))
          KpiCard("Total Bills", "${monthBills.size}", Icons.Rounded.Description, IndigoInfo, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          KpiCard("Check Pending", "${pendingBills.size}", Icons.Rounded.RateReview, AmberWarn, Modifier.weight(1f))
          KpiCard("Appr. Pending", "${checkedBills.size}", Icons.Rounded.HourglassTop, CrimsonErr, Modifier.weight(1f))
          KpiCard("Approved", "${approvedBills.size}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
        }
      }

      // DA Wise Status
      val daNames = (reqIous.map { it.daName } + monthBills.map { it.daName }).toSortedSet()
      item { SectionHeader("DA-Wise Status (${Formatters.fmtMonthLabel(month)})", Icons.Rounded.Group, NavyPrimary) }
      if (daNames.isEmpty()) {
        item { EmptyStateCard("No Activity", "No IOUs or bills recorded for ${Formatters.fmtMonthLabel(month)}") }
      } else {
        items(daNames.toList(), key = { "da_$it" }) { da ->
          val dIou = reqIous.count { it.daName == da }
          val dBills = monthBills.filter { it.daName == da }
          val dChk = dBills.count { it.status == "red" }
          val dApprWait = dBills.count { it.status == "orange" }
          val dDone = dBills.count { it.status == "green" }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(da, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(6.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill("IOU: $dIou", IndigoSoftColor, CyanIou)
                StatusPill("Bills: ${dBills.size}", IndigoSoftColor, IndigoInfo)
                StatusPill("Check: $dChk", AmberSoft, AmberWarn)
                StatusPill("Appr: $dApprWait", CrimsonSoft, CrimsonErr)
                StatusPill("Done: $dDone", EmeraldSoft, EmeraldOk)
              }
            }
          }
        }
      }

      // Approved Bill vs IOU Balance
      val iouTotalsByDa = monthIous.groupBy { it.daName }.mapValues { (_, list) -> list.sumOf { it.effectiveAmount } }
      val apprByDa = approvedBills.groupBy { it.daName }.mapValues { (_, list) ->
        list.sumOf { it.totalAmount } to list.sumOf { it.bundleQty }
      }
      val balDas = (iouTotalsByDa.keys + apprByDa.keys).toSortedSet()
      if (balDas.isNotEmpty()) {
        item { SectionHeader("Approved Bill vs IOU Balance", Icons.Rounded.AccountBalanceWallet, TealAccent) }
        items(balDas.toList(), key = { "bal_$it" }) { da ->
          val iouAmt = iouTotalsByDa[da] ?: 0.0
          val (apprAmt, bund) = apprByDa[da] ?: (0.0 to 0)
          val balance = apprAmt - iouAmt
          val isDue = balance < 0
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(da, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusPill(if (isDue) "Due" else "Clear", if (isDue) CrimsonSoft else EmeraldSoft, if (isDue) CrimsonErr else EmeraldOk)
              }
              Spacer(Modifier.height(6.dp))
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BalanceCol("IOU", "৳${Formatters.fmtMoney(iouAmt)}")
                BalanceCol("Approved", "৳${Formatters.fmtMoney(apprAmt)}")
                BalanceCol("Balance", "৳${Formatters.fmtMoney(balance)}", if (isDue) CrimsonErr else EmeraldOk)
                BalanceCol("Bundle", "$bund")
              }
            }
          }
        }
      }

      // Unbilled IOUs
      item { SectionHeader("Unbilled IOUs (${unbilledIous.size})", Icons.Rounded.Warning, CrimsonErr) }
      if (unbilledIous.isEmpty()) {
        item { EmptyStateCard("All Clear", "Every bill-required IOU has been billed") }
      } else {
        items(unbilledIous, key = { "unb_${it.id}" }) { iou ->
          val age = Formatters.daysAgo(iou.date)
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CrimsonSoft.copy(alpha = 0.45f),
            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonErr.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${iou.daName} • ${iou.territory}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${Formatters.fmtDateDisplay(iou.date)} • ${iou.type} • ${age}d pending", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text("৳${Formatters.fmtMoney(iou.taka)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = CrimsonErr, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // Online Users (shown to all roles)
    item { SectionHeader("Online Users (${state.onlineUsers.size})", Icons.Rounded.Public, EmeraldOk) }
    if (state.onlineUsers.isEmpty()) {
      item { EmptyStateCard("No Active Presence", "Active users appear here when connected", Icons.Rounded.Public) }
    } else {
      items(state.onlineUsers, key = { "on_${it.key}" }) { ou ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(EmeraldOk))
            Column(modifier = Modifier.weight(1f)) {
              Text("${ou.name} (${UserRole.fromKey(ou.role).shortLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${ou.location} • ${ou.ip}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun BalanceCol(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
  Column {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), color = color, fontWeight = FontWeight.Bold)
  }
}

private val IndigoSoftColor = Color(0xFFE0E7FF)
