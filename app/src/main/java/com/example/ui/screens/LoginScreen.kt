package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.FirebaseConfig
import com.example.ui.components.RolePill
import com.example.ui.components.SyncBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.viewmodel.AppUiState

@Composable
fun LoginScreen(
  state: AppUiState,
  onLookupUserId: (String) -> Unit,
  onSignInUser: (String) -> Unit,
  onSignInEmail: (String, String) -> Unit,
  onBootstrapAdmin: (String, String, String, String, String, String) -> Unit,
  onRetrySync: () -> Unit,
) {
  var useEmailMode by remember { mutableStateOf(false) }
  var userId by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var showSetupDialog by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(NavyDeep, NavyPrimary, Color(0xFF0F4C5C)),
        )
      )
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 460.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Sync Indicator
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        SyncBadge(state = state.syncState, onClick = onRetrySync)
      }
      Spacer(Modifier.height(12.dp))

      // Brand Emblem
      Box(
        modifier = Modifier
          .size(68.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(TealAccent.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.MedicalServices,
          contentDescription = "Monico Pharma",
          tint = Color(0xFF5EEAD4),
          modifier = Modifier.size(38.dp),
        )
      }
      Spacer(Modifier.height(12.dp))
      Text(
        "MONICO PHARMA LTD",
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        "Unified Delivery, IOU & Office Bill Suite",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.78f),
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(24.dp))

      // Login Card
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(22.dp)) {
          Text(
            "Secure Sign In",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            "Connected to ${FirebaseConfig.PROJECT_ID}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(14.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = !useEmailMode,
              onClick = { useEmailMode = false },
              label = { Text("User ID") },
              leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
              selected = useEmailMode,
              onClick = { useEmailMode = true },
              label = { Text("Firebase Email") },
              leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
          }
          Spacer(Modifier.height(12.dp))

          if (!useEmailMode) {
            OutlinedTextField(
              value = userId,
              onValueChange = {
                userId = it
                onLookupUserId(it)
              },
              label = { Text("User ID / Username") },
              placeholder = { Text("e.g. DA-001") },
              leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
              trailingIcon = {
                if (state.loginLookup.isSearching) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("login_userid_input"),
            )

            AnimatedVisibility(visible = state.loginLookup.user != null) {
              val found = state.loginLookup.user
              if (found != null) {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(14.dp),
                  border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    UserAvatar(name = found.name, photoUrl = found.photoUrl, size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(found.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                      Text("${found.depot} Depot • ${found.userId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Spacer(Modifier.height(4.dp))
                      RolePill(found.role)
                    }
                  }
                }
              }
            }

            if (!state.loginLookup.error.isNullOrBlank()) {
              Text(
                state.loginLookup.error,
                color = CrimsonErr,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
              )
            }
          } else {
            OutlinedTextField(
              value = email,
              onValueChange = { email = it },
              label = { Text("Email Address") },
              leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("login_email_input"),
            )
          }

          Spacer(Modifier.height(12.dp))

          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            enabled = useEmailMode || state.loginLookup.user != null,
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = if (showPassword) "Hide password" else "Show password",
                )
              }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
              if (useEmailMode) onSignInEmail(email, password) else onSignInUser(password)
            }),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("login_password_input"),
          )

          if (!state.loginError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(color = CrimsonSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
              Text(
                state.loginError,
                color = CrimsonErr,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          Spacer(Modifier.height(18.dp))

          Button(
            onClick = { if (useEmailMode) onSignInEmail(email, password) else onSignInUser(password) },
            enabled = !state.isBusy && password.isNotEmpty() && (useEmailMode || state.loginLookup.user != null),
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("login_button"),
          ) {
            if (state.isBusy) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(8.dp))
              Text("Sign In", fontWeight = FontWeight.Bold)
            }
          }

          Spacer(Modifier.height(8.dp))
          TextButton(
            onClick = { showSetupDialog = true },
            modifier = Modifier.align(Alignment.CenterHorizontally),
          ) {
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("First-time setup? Create Admin", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Spacer(Modifier.height(16.dp))
      Text(
        "Kushtia Depot • Role-Based Access Enabled",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.65f),
      )
    }
  }

  if (showSetupDialog) {
    FirstRunAdminDialog(
      onDismiss = { showSetupDialog = false },
      onCreate = { uid, name, phone, depot, mail, pwd ->
        showSetupDialog = false
        onBootstrapAdmin(uid, name, phone, depot, mail, pwd)
      },
    )
  }
}

@Composable
private fun FirstRunAdminDialog(
  onDismiss: () -> Unit,
  onCreate: (String, String, String, String, String, String) -> Unit,
) {
  var uid by remember { mutableStateOf("ADMIN-01") }
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var depot by remember { mutableStateOf("Kushtia") }
  var email by remember { mutableStateOf("") }
  var pass by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("First-Time Admin Setup", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Creates the initial Super Admin only when no users exist yet in Firebase.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(uid, { uid = it }, label = { Text("User ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(depot, { depot = it }, label = { Text("Depot") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it }, label = { Text("Email (optional for Auth)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          pass,
          { pass = it },
          label = { Text("Password (min 6 chars)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(uid, name, phone, depot, email, pass) },
        enabled = uid.isNotBlank() && name.isNotBlank() && pass.length >= 6,
      ) { Text("Create Admin") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
