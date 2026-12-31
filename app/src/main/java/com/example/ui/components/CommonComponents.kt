package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.SyncState
import com.example.model.UserRole
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import java.util.Calendar

@Composable
fun SyncBadge(state: SyncState, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val (label, icon, bg, fg) = when (state) {
    SyncState.SYNCED -> Quad("Synced", Icons.Rounded.CloudDone, EmeraldSoft, EmeraldOk)
    SyncState.CONNECTING -> Quad("Syncing", Icons.Rounded.CloudSync, IndigoSoft, IndigoInfo)
    SyncState.OFFLINE -> Quad("Offline", Icons.Rounded.CloudOff, AmberSoft, AmberWarn)
    SyncState.ERROR -> Quad("Error", Icons.Rounded.CloudOff, CrimsonSoft, CrimsonErr)
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(50),
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.SemiBold)
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun RolePill(role: UserRole) {
  val (bg, fg) = when (role) {
    UserRole.SYSTEMADMIN -> Color(0xFF0F766E) to Color.White
    UserRole.POWERADMIN -> Color(0xFF7C3AED) to Color.White
    UserRole.SUPERADMIN -> NavyDeep to Color.White
    UserRole.ADMIN -> EmeraldOk to Color.White
    UserRole.USER -> IndigoSoft to IndigoInfo
  }
  Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
    Text(
      text = role.label,
      color = fg,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun StatusPill(text: String, bg: Color, fg: Color) {
  Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
    Text(
      text = text,
      color = fg,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun UserAvatar(name: String, photoUrl: String, size: Dp = 40.dp) {
  if (Formatters.isSafeHttpUrl(photoUrl)) {
    AsyncImage(
      model = photoUrl,
      contentDescription = name,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .size(size)
        .clip(CircleShape)
        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
  } else {
    Box(
      modifier = Modifier
        .size(size)
        .clip(CircleShape)
        .background(Brush.linearGradient(listOf(NavyPrimary, TealAccent))),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = Formatters.initials(name),
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = (size.value * 0.36f).sp,
      )
    }
  }
}

@Composable
fun KpiCard(
  label: String,
  value: String,
  icon: ImageVector,
  accent: Color,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    shadowElevation = 2.dp,
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          value,
          style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
          color = accent,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(accent.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
      }
    }
  }
}

@Composable
fun SectionHeader(title: String, icon: ImageVector, accent: Color = MaterialTheme.colorScheme.primary) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 12.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    Text(
      title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = accent,
    )
  }
}

@Composable
fun EmptyStateCard(title: String, subtitle: String, icon: ImageVector = Icons.Rounded.Inbox) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 28.dp, horizontal = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(36.dp))
      Spacer(Modifier.height(8.dp))
      Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      Spacer(Modifier.height(2.dp))
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
fun MonthFilterBar(
  monthYm: String,
  onMonthChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cur = Formatters.currentMonthIso()
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(onClick = { onMonthChange(shiftMonth(monthYm.ifBlank { cur }, -1)) }) {
        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
          Formatters.fmtMonthLabel(monthYm),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
          selected = monthYm == cur,
          onClick = { onMonthChange(cur) },
          label = { Text("This", style = MaterialTheme.typography.labelMedium) },
        )
        Spacer(Modifier.width(4.dp))
        FilterChip(
          selected = monthYm.isBlank(),
          onClick = { onMonthChange("") },
          label = { Text("All", style = MaterialTheme.typography.labelMedium) },
        )
        IconButton(onClick = { onMonthChange(shiftMonth(monthYm.ifBlank { cur }, 1)) }) {
          Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
        }
      }
    }
  }
}

private fun shiftMonth(ym: String, delta: Int): String {
  val parts = ym.split("-")
  val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
  val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
  val cal = Calendar.getInstance()
  cal.set(y, m, 1)
  cal.add(Calendar.MONTH, delta)
  return "${cal.get(Calendar.YEAR)}-${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"
}

@Composable
fun DatePickerField(
  label: String,
  valueIso: String,
  onDateSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val openPicker = {
    val parts = valueIso.split("-")
    val cal = Calendar.getInstance()
    val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
    val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
    val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
    DatePickerDialog(context, { _, yr, mo, dy ->
      onDateSelected("$yr-${(mo + 1).toString().padStart(2, '0')}-${dy.toString().padStart(2, '0')}")
    }, y, m, d).show()
  }
  OutlinedTextField(
    value = Formatters.fmtDateDisplay(valueIso),
    onValueChange = {},
    label = { Text(label) },
    readOnly = true,
    singleLine = true,
    trailingIcon = {
      IconButton(onClick = openPicker) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick $label")
      }
    },
    modifier = modifier.clickable(onClick = openPicker),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(
  label: String,
  selected: String,
  options: List<String>,
  onSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded },
    modifier = modifier,
  ) {
    OutlinedTextField(
      value = selected,
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      options.forEach { opt ->
        DropdownMenuItem(
          text = { Text(opt) },
          onClick = {
            onSelected(opt)
            expanded = false
          },
        )
      }
    }
  }
}

@Composable
fun ConfirmDialog(
  title: String,
  message: String,
  confirmLabel: String = "Confirm",
  isDanger: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = { Text(message) },
    confirmButton = {
      TextButton(
        onClick = {
          onConfirm()
          onDismiss()
        },
        colors = if (isDanger) ButtonDefaults.textButtonColors(contentColor = CrimsonErr) else ButtonDefaults.textButtonColors(),
      ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
