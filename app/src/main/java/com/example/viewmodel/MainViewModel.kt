package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BillRepository
import com.example.data.FirebaseRtdbClient
import com.example.data.SessionManager
import com.example.model.AppSuite
import com.example.model.AppTab
import com.example.model.AppUser
import com.example.model.CleaningBill
import com.example.model.DeletePreviewRow
import com.example.model.DeliveryBill
import com.example.model.DinnerBill
import com.example.model.ExpenseItem
import com.example.model.HolidayInfo
import com.example.model.HsabBill
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.OnlineUser
import com.example.model.SyncState
import com.example.model.TopSheetReport
import com.example.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LoginLookupState(
  val isSearching: Boolean = false,
  val user: AppUser? = null,
  val storedCredential: String = "",
  val error: String? = null,
)

data class AppUiState(
  val currentUser: AppUser? = null,
  val isCheckingSession: Boolean = true,
  val isBusy: Boolean = false,
  val syncState: SyncState = SyncState.CONNECTING,
  val loginLookup: LoginLookupState = LoginLookupState(),
  val loginError: String? = null,
  val globalMonth: String = Formatters.currentMonthIso(),
  val activeSuite: AppSuite = AppSuite.DELIVERY,
  val activeTab: AppTab = AppTab.DELIVERY_DASHBOARD,
  val message: String? = null,
  val errorMessage: String? = null,

  // Delivery & IOU data
  val users: List<AppUser> = emptyList(),
  val onlineUsers: List<OnlineUser> = emptyList(),
  val bills: List<DeliveryBill> = emptyList(),
  val ious: List<IouItem> = emptyList(),
  val allIous: List<IouItem> = emptyList(),
  val topSheets: List<TopSheetReport> = emptyList(),

  // Editing drafts
  val editingBill: DeliveryBill? = null,
  val prefillIou: IouItem? = null,
  val editingIou: IouItem? = null,
  val editingDinner: DinnerBill? = null,
  val editingHsab: HsabBill? = null,

  // Office Bills data
  val lunchBills: List<LunchBill> = emptyList(),
  val cleaningBills: List<CleaningBill> = emptyList(),
  val dinnerBills: List<DinnerBill> = emptyList(),
  val hsabBills: List<HsabBill> = emptyList(),
  val holidaysByYear: Map<Int, List<HolidayInfo>> = emptyMap(),

  // Settings / Backup
  val lastBackupJson: String? = null,
  val deletePreview: List<DeletePreviewRow> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val sessionManager = SessionManager(application)
  private val client = FirebaseRtdbClient()
  private val repo = BillRepository(client, sessionManager)

  private val _uiState = MutableStateFlow(AppUiState())
  val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

  private var syncLoopJob: Job? = null
  private var lookupJob: Job? = null

  init {
    restoreSession()
  }

  private fun restoreSession() {
    viewModelScope.launch {
      val saved = sessionManager.loadUser()
      if (saved != null) {
        val active = repo.checkUserStillActive(saved.key)
        if (!active) {
          sessionManager.clearUser()
          _uiState.update { it.copy(isCheckingSession = false, currentUser = null, loginError = "Your account has been deactivated.") }
          return@launch
        }
        _uiState.update { it.copy(isCheckingSession = false, currentUser = saved, activeTab = AppTab.DELIVERY_DASHBOARD) }
        onAuthenticated(saved)
      } else {
        _uiState.update { it.copy(isCheckingSession = false) }
        checkConnection()
      }
    }
  }

  private suspend fun checkConnection() {
    val ok = client.ping()
    _uiState.update { it.copy(syncState = if (ok) SyncState.SYNCED else SyncState.OFFLINE) }
  }

  private fun onAuthenticated(user: AppUser) {
    viewModelScope.launch { repo.setOnlinePresence(user) }
    refreshAll()
    loadHolidaysForYear(Formatters.currentMonthIso().substringBefore("-").toIntOrNull() ?: 2026)
    startRealtimePolling()
  }

  /** Periodic background refresh keeps dashboards, IOUs, bills, and presence synced in real time. */
  private fun startRealtimePolling() {
    syncLoopJob?.cancel()
    syncLoopJob = viewModelScope.launch {
      while (isActive) {
        delay(20_000L)
        if (_uiState.value.currentUser != null) {
          silentSync()
        }
      }
    }
  }

  private suspend fun silentSync() {
    val month = _uiState.value.globalMonth
    val billsRes = repo.fetchAllBills()
    val iousRes = repo.fetchIous(month)
    val onlineRes = repo.fetchOnlineUsers()
    val lunchRes = repo.fetchLunchBills()
    val cleanRes = repo.fetchCleaningBills()
    val dinnerRes = repo.fetchDinnerBills()
    val hsabRes = repo.fetchHsabBills()
    val anyOk = billsRes.isSuccess || iousRes.isSuccess || lunchRes.isSuccess
    _uiState.update { st ->
      st.copy(
        syncState = if (anyOk) SyncState.SYNCED else SyncState.OFFLINE,
        bills = billsRes.getOrDefault(st.bills),
        ious = iousRes.getOrDefault(st.ious),
        onlineUsers = onlineRes.getOrDefault(st.onlineUsers),
        lunchBills = lunchRes.getOrDefault(st.lunchBills),
        cleaningBills = cleanRes.getOrDefault(st.cleaningBills),
        dinnerBills = dinnerRes.getOrDefault(st.dinnerBills),
        hsabBills = hsabRes.getOrDefault(st.hsabBills),
      )
    }
  }

  fun refreshAll() {
    viewModelScope.launch {
      _uiState.update { it.copy(syncState = SyncState.CONNECTING) }
      val month = _uiState.value.globalMonth
      val usersRes = repo.fetchAllUsers()
      val onlineRes = repo.fetchOnlineUsers()
      val billsRes = repo.fetchAllBills()
      val iousRes = repo.fetchIous(month)
      val allIousRes = repo.fetchAllIousRaw()
      val tsRes = repo.fetchTopSheets()
      val lunchRes = repo.fetchLunchBills()
      val cleanRes = repo.fetchCleaningBills()
      val dinnerRes = repo.fetchDinnerBills()
      val hsabRes = repo.fetchHsabBills()
      val anyOk = billsRes.isSuccess || iousRes.isSuccess || usersRes.isSuccess || lunchRes.isSuccess
      _uiState.update { st ->
        st.copy(
          syncState = if (anyOk) SyncState.SYNCED else SyncState.OFFLINE,
          users = usersRes.getOrDefault(st.users),
          onlineUsers = onlineRes.getOrDefault(st.onlineUsers),
          bills = billsRes.getOrDefault(st.bills),
          ious = iousRes.getOrDefault(st.ious),
          allIous = allIousRes.getOrDefault(st.allIous),
          topSheets = tsRes.getOrDefault(st.topSheets),
          lunchBills = lunchRes.getOrDefault(st.lunchBills),
          cleaningBills = cleanRes.getOrDefault(st.cleaningBills),
          dinnerBills = dinnerRes.getOrDefault(st.dinnerBills),
          hsabBills = hsabRes.getOrDefault(st.hsabBills),
        )
      }
    }
  }

  // ---- LOGIN & SESSION ----

  fun lookupUserId(input: String) {
    lookupJob?.cancel()
    val q = input.trim()
    if (q.isEmpty()) {
      _uiState.update { it.copy(loginLookup = LoginLookupState(), loginError = null) }
      return
    }
    lookupJob = viewModelScope.launch {
      _uiState.update { it.copy(loginLookup = LoginLookupState(isSearching = true), loginError = null) }
      delay(350L)
      val res = repo.lookupUser(q)
      if (res.isSuccess) {
        val (u, cred) = res.getOrThrow()
        _uiState.update { it.copy(loginLookup = LoginLookupState(user = u, storedCredential = cred)) }
      } else {
        _uiState.update { it.copy(loginLookup = LoginLookupState(error = res.exceptionOrNull()?.message ?: "User not found")) }
      }
    }
  }

  fun signInLookedUpUser(password: String) {
    val lookup = _uiState.value.loginLookup
    val user = lookup.user ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, loginError = null) }
      val res = repo.verifyUserLogin(user, lookup.storedCredential, password)
      _uiState.update { st ->
        if (res.isSuccess) {
          st.copy(
            isBusy = false,
            currentUser = res.getOrThrow(),
            loginLookup = LoginLookupState(),
            loginError = null,
            activeSuite = AppSuite.DELIVERY,
            activeTab = AppTab.DELIVERY_DASHBOARD,
          )
        } else {
          st.copy(isBusy = false, loginError = res.exceptionOrNull()?.message ?: "Login failed")
        }
      }
      if (res.isSuccess) onAuthenticated(res.getOrThrow())
    }
  }

  fun signInWithEmail(email: String, password: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, loginError = null) }
      val res = repo.signInWithFirebaseEmail(email, password)
      _uiState.update { st ->
        if (res.isSuccess) {
          st.copy(isBusy = false, currentUser = res.getOrThrow(), loginError = null, activeTab = AppTab.DELIVERY_DASHBOARD)
        } else {
          st.copy(isBusy = false, loginError = res.exceptionOrNull()?.message ?: "Sign-in failed")
        }
      }
      if (res.isSuccess) onAuthenticated(res.getOrThrow())
    }
  }

  fun bootstrapFirstAdmin(
    userId: String,
    name: String,
    phone: String,
    depot: String,
    email: String,
    password: String,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, loginError = null) }
      val res = repo.bootstrapFirstAdmin(userId, name, phone, depot, email, password)
      _uiState.update { st ->
        if (res.isSuccess) {
          st.copy(isBusy = false, currentUser = res.getOrThrow(), message = "Admin account created")
        } else {
          st.copy(isBusy = false, loginError = res.exceptionOrNull()?.message)
        }
      }
      if (res.isSuccess) onAuthenticated(res.getOrThrow())
    }
  }

  fun logout() {
    val user = _uiState.value.currentUser
    syncLoopJob?.cancel()
    viewModelScope.launch {
      if (user != null) repo.removeOnlinePresence(user.key)
      client.clearAuth()
      sessionManager.clearUser()
      _uiState.value = AppUiState(isCheckingSession = false, syncState = SyncState.SYNCED)
    }
  }

  // ---- NAVIGATION & FILTER ----

  fun switchSuite(suite: AppSuite) {
    val defaultTab = when (suite) {
      AppSuite.DELIVERY -> AppTab.DELIVERY_DASHBOARD
      AppSuite.OFFICE -> AppTab.OFFICE_DASHBOARD
    }
    _uiState.update { it.copy(activeSuite = suite, activeTab = defaultTab) }
  }

  fun selectTab(tab: AppTab) {
    _uiState.update { it.copy(activeSuite = tab.suite, activeTab = tab) }
  }

  fun setGlobalMonth(monthYm: String) {
    _uiState.update { it.copy(globalMonth = monthYm) }
    viewModelScope.launch {
      val ious = repo.fetchIous(monthYm).getOrDefault(_uiState.value.ious)
      _uiState.update { it.copy(ious = ious) }
    }
  }

  fun clearMessage() = _uiState.update { it.copy(message = null, errorMessage = null) }

  private fun notifyOk(msg: String) = _uiState.update { it.copy(message = msg, isBusy = false) }
  private fun notifyErr(err: Throwable?, fallback: String = "Operation failed") =
    _uiState.update { it.copy(errorMessage = err?.message ?: fallback, isBusy = false) }

  // ---- PROFILE & USERS ----

  fun updateMyProfile(name: String, phone: String, depot: String, username: String, photoUrl: String) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.updateProfile(cur.key, name, phone, depot, username, photoUrl)
      if (res.isSuccess) {
        val updated = cur.copy(name = name, phone = phone, depot = depot, username = username, photoUrl = photoUrl)
        sessionManager.saveUser(updated)
        _uiState.update { it.copy(currentUser = updated) }
        notifyOk("Profile updated")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun changeMyPassword(currentPass: String, newPass: String) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.changePassword(cur.key, currentPass, newPass)
      if (res.isSuccess) notifyOk("Password updated") else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveUser(
    existingKey: String?,
    userId: String,
    name: String,
    phone: String,
    depot: String,
    username: String,
    email: String,
    password: String,
    role: UserRole,
    photoUrl: String,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveUser(existingKey, userId, name, phone, depot, username, email, password, role, photoUrl)
      if (res.isSuccess) {
        notifyOk(if (existingKey == null) "User created" else "User updated")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleUserActive(user: AppUser) {
    viewModelScope.launch {
      val res = repo.toggleUserActive(user.key, !user.isActive)
      if (res.isSuccess) {
        notifyOk(if (user.isActive) "${user.name} deactivated" else "${user.name} activated")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteUser(user: AppUser) {
    viewModelScope.launch {
      val res = repo.deleteUser(user.key)
      if (res.isSuccess) {
        notifyOk("User removed")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- DELIVERY BILLS ----

  fun startBillFromIou(iou: IouItem) {
    _uiState.update {
      it.copy(
        editingBill = null,
        prefillIou = iou,
        activeSuite = AppSuite.DELIVERY,
        activeTab = AppTab.DELIVERY_ENTRY,
      )
    }
  }

  fun startEditBill(bill: DeliveryBill) {
    _uiState.update {
      it.copy(
        editingBill = bill,
        prefillIou = null,
        activeSuite = AppSuite.DELIVERY,
        activeTab = AppTab.DELIVERY_ENTRY,
      )
    }
  }

  fun cancelBillEdit() {
    _uiState.update { it.copy(editingBill = null, prefillIou = null) }
  }

  fun submitDeliveryBill(bill: DeliveryBill, isEditing: Boolean) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val prevIouId = _uiState.value.editingBill?.iouId
      val prevIou = if (isEditing && prevIouId != null && prevIouId != bill.iouId) {
        _uiState.value.allIous.firstOrNull { it.id == prevIouId }
      } else null
      val res = repo.saveDeliveryBill(bill, isEditing, prevIou)
      if (res.isSuccess) {
        val nextTab = if (bill.status == "green") AppTab.DELIVERY_APPROVED else AppTab.DELIVERY_HISTORY
        _uiState.update { it.copy(editingBill = null, prefillIou = null, activeTab = nextTab) }
        notifyOk(when {
          bill.status == "draft" -> "Draft saved"
          isEditing -> "Bill updated"
          else -> "Bill submitted"
        })
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDeduction(bill: DeliveryBill, updatedExpenses: List<ExpenseItem>, remarks: String) {
    val user = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDeduction(bill, updatedExpenses, remarks, user.name, user.role == UserRole.SUPERADMIN)
      if (res.isSuccess) {
        notifyOk("Checking & deduction saved")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun approveBill(bill: DeliveryBill) {
    val user = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.approveBill(bill, user.name)
      if (res.isSuccess) {
        notifyOk("Bill approved")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDeliveryBill(bill: DeliveryBill) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.deleteDeliveryBill(bill)
      if (res.isSuccess) {
        notifyOk(if (!bill.iouId.isNullOrBlank()) "Bill deleted (linked IOU reactivated)" else "Bill deleted")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- IOU ----

  fun startEditIou(iou: IouItem) = _uiState.update { it.copy(editingIou = iou, activeTab = AppTab.DELIVERY_IOU) }
  fun cancelEditIou() = _uiState.update { it.copy(editingIou = null) }

  fun saveIou(item: IouItem, isEditing: Boolean) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveIou(item, isEditing)
      if (res.isSuccess) {
        _uiState.update { it.copy(editingIou = null) }
        notifyOk(if (isEditing) "IOU updated" else "IOU saved")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun settleBillPayment(prevIou: IouItem, extraPayable: Double, linkedBillKey: String) {
    val user = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.settleBillPaymentOntoPrevIou(prevIou, extraPayable, linkedBillKey, user.name)
      if (res.isSuccess) {
        notifyOk("Extra payable (${Formatters.fmtMoney(extraPayable)}) applied to previous IOU")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteIou(item: IouItem) {
    viewModelScope.launch {
      val res = repo.deleteIou(item)
      if (res.isSuccess) {
        notifyOk("IOU deleted")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- TOP SHEETS ----

  fun generateTopSheet(monthYm: String, salesInput: Double) {
    val user = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.generateTopSheet(monthYm, salesInput, user.name, _uiState.value.bills)
      if (res.isSuccess) {
        notifyOk("Report generated: ${res.getOrThrow().reportId}")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- SETTINGS: BACKUP / RESTORE / DELETE ----

  fun exportBackup(monthYm: String, nodes: List<String>, onReady: (String, String) -> Unit) {
    val user = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.exportBackupJson(monthYm, nodes, user.name)
      if (res.isSuccess) {
        val json = res.getOrThrow()
        val suffix = monthYm.ifBlank { "all-months" }
        _uiState.update { it.copy(isBusy = false, lastBackupJson = json, message = "Backup ready ($suffix)") }
        onReady("bill-mgmt-backup-$suffix.json", json)
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun restoreBackup(jsonText: String, replaceMode: Boolean, nodes: Set<String>) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.restoreBackupJson(jsonText, replaceMode, nodes)
      if (res.isSuccess) {
        notifyOk("Restore complete:\n${res.getOrThrow()}")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun previewDeleteMonth(monthYm: String, nodes: List<String>) {
    viewModelScope.launch {
      val rows = repo.previewDeleteMonth(monthYm, nodes)
      _uiState.update { it.copy(deletePreview = rows) }
    }
  }

  fun deleteMonthData(monthYm: String, nodes: List<String>) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.deleteMonthNodes(monthYm, nodes)
      if (res.isSuccess) {
        _uiState.update { it.copy(deletePreview = emptyList()) }
        notifyOk("Deleted:\n${res.getOrThrow()}")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- OFFICE BILLS ----

  fun loadHolidaysForYear(year: Int) {
    if (_uiState.value.holidaysByYear.containsKey(year)) return
    viewModelScope.launch {
      val list = repo.fetchHolidays(year)
      _uiState.update { it.copy(holidaysByYear = it.holidaysByYear + (year to list)) }
    }
  }

  fun saveLunchBill(b: LunchBill) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveLunchBill(b)
      if (res.isSuccess) { notifyOk("Lunch bill saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteLunchBill(id: String) {
    viewModelScope.launch {
      val res = repo.deleteLunchBill(id)
      if (res.isSuccess) { notifyOk("Lunch bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveCleaningBill(b: CleaningBill) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveCleaningBill(b)
      if (res.isSuccess) { notifyOk("Cleaning bill saved — ${b.billNo}"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteCleaningBill(id: String) {
    viewModelScope.launch {
      val res = repo.deleteCleaningBill(id)
      if (res.isSuccess) { notifyOk("Cleaning bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun startEditDinner(b: DinnerBill) = _uiState.update { it.copy(editingDinner = b, activeTab = AppTab.OFFICE_DINNER) }
  fun cancelEditDinner() = _uiState.update { it.copy(editingDinner = null) }

  fun saveDinnerBill(b: DinnerBill) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDinnerBill(b)
      if (res.isSuccess) {
        _uiState.update { it.copy(editingDinner = null) }
        notifyOk(if (b.id.isBlank()) "Dinner bill saved" else "Dinner bill updated")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDinnerBill(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDinnerBill(id)
      if (res.isSuccess) { notifyOk("Dinner bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun startEditHsab(b: HsabBill) = _uiState.update { it.copy(editingHsab = b, activeTab = AppTab.OFFICE_HSAB) }
  fun cancelEditHsab() = _uiState.update { it.copy(editingHsab = null) }

  fun saveHsabBill(b: HsabBill) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveHsabBill(b)
      if (res.isSuccess) {
        _uiState.update { it.copy(editingHsab = null) }
        notifyOk(if (b.id.isBlank()) "HSAB bill saved — ${b.billNo}" else "HSAB bill updated")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteHsabBill(id: String) {
    viewModelScope.launch {
      val res = repo.deleteHsabBill(id)
      if (res.isSuccess) { notifyOk("HSAB bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  override fun onCleared() {
    syncLoopJob?.cancel()
    super.onCleared()
  }
}
