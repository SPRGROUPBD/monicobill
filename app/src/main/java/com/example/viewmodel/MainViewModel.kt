package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BillRepository
import com.example.data.FirebaseConfig
import com.example.data.FirebaseRtdbClient
import com.example.data.SessionManager
import com.example.model.AppSuite
import com.example.model.AppTab
import com.example.model.AppUser
import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttHoliday
import com.example.model.AttStaffUser
import com.example.model.AttendanceRecord
import com.example.model.BankDeposit
import com.example.model.BankItem
import com.example.model.CleaningBill
import com.example.model.CompanyConfig
import com.example.model.ConvBill
import com.example.model.ConvIou
import com.example.model.ConvLocation
import com.example.model.DamageRepacking
import com.example.model.DccApplicant
import com.example.model.DccApplication
import com.example.model.DccForm
import com.example.model.DccMgmtPerson
import com.example.model.DccUserAccount
import com.example.model.DeletePreviewRow
import com.example.model.DeliveryBill
import com.example.model.DepotBillItem
import com.example.model.DepotCategory
import com.example.model.DepotConfig
import com.example.model.DepotParticular
import com.example.model.DinnerBill
import com.example.model.DmgChallan
import com.example.model.DmgProduct
import com.example.model.DmgReason
import com.example.model.DmgSignatures
import com.example.model.DoctorHonorarium
import com.example.model.ExpenseItem
import com.example.model.HolidayInfo
import com.example.model.HonDoctor
import com.example.model.HonMpo
import com.example.model.HonPayOrder
import com.example.model.HonSalesAlloc
import com.example.model.HonSalesEntry
import com.example.model.HonSettings
import com.example.model.HsabBill
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.OnlineUser
import com.example.model.SyncState
import com.example.model.TopSheetReport
import com.example.model.TransportBill
import com.example.model.UserRole
import com.example.print.PrintHelper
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

  // Conveyance Bill data
  val convBills: List<ConvBill> = emptyList(),
  val convIous: List<ConvIou> = emptyList(),
  val convLocations: List<ConvLocation> = emptyList(),

  // Bank Deposit data
  val banks: List<BankItem> = emptyList(),
  val bankDeposits: List<BankDeposit> = emptyList(),

  // Depot Bill data
  val depotCategories: List<DepotCategory> = emptyList(),
  val depotParticulars: List<DepotParticular> = emptyList(),
  val depotBills: List<DepotBillItem> = emptyList(),

  // AccuDesk Operations modules
  val attendanceRecords: List<AttendanceRecord> = emptyList(),
  val transportBills: List<TransportBill> = emptyList(),
  val damageRepackings: List<DamageRepacking> = emptyList(),
  val dccApplications: List<DccApplication> = emptyList(),
  val doctorHonorariums: List<DoctorHonorarium> = emptyList(),

  // Upgraded Attendance & Payroll module
  val attConfig: AttConfig = AttConfig(),
  val attStaff: List<AttStaffUser> = emptyList(),
  val attUserImages: Map<String, String> = emptyMap(),
  val attHolidays: List<AttHoliday> = emptyList(),
  val attSignatures: Map<String, String> = emptyMap(),
  val attByDate: Map<String, Map<String, AttDayRecord>> = emptyMap(),

  // Upgraded Damage & Repacking module
  val dmgProducts: List<DmgProduct> = emptyList(),
  val dmgReasons: List<DmgReason> = emptyList(),
  val dmgRefR: Int = 0,
  val dmgRefD: Int = 0,
  val dmgHistory: List<DmgChallan> = emptyList(),
  val dmgSignatures: DmgSignatures = DmgSignatures(),

  // Upgraded DCC Application module
  val dccForms: List<DccForm> = emptyList(),
  val dccApplicants: List<DccApplicant> = emptyList(),
  val dccAmList: List<DccMgmtPerson> = emptyList(),
  val dccRsmList: List<DccMgmtPerson> = emptyList(),
  val dccUsers: List<DccUserAccount> = emptyList(),

  // Upgraded Doctor Honorarium module
  val honDoctors: List<HonDoctor> = emptyList(),
  val honMpos: List<HonMpo> = emptyList(),
  val honPayOrders: List<HonPayOrder> = emptyList(),
  val honMpoSalesByMonth: Map<String, Map<String, HonSalesEntry>> = emptyMap(),
  val honSalesWiseByMonth: Map<String, Map<String, Map<String, HonSalesAlloc>>> = emptyMap(),
  val honHoldupsByMonth: Map<String, Set<String>> = emptyMap(),
  val honAreas: List<String> = emptyList(),
  val honSettings: HonSettings = HonSettings(),

  // Multi-company, multi-depot & Setting state
  val companies: List<CompanyConfig> = listOf(FirebaseConfig.defaultCompany()),
  val activeCompany: CompanyConfig = FirebaseConfig.defaultCompany(),
  val selectedCompanyFilterId: String = FirebaseConfig.DEFAULT_COMPANY_ID,
  val depots: List<DepotConfig> = listOf(FirebaseConfig.defaultDepot()),
  val activeDepot: DepotConfig = FirebaseConfig.defaultDepot(),
  val depotUsers: List<AppUser> = emptyList(),
  val selectedDepotFilterId: String = FirebaseConfig.DEFAULT_DEPOT_ID,
  val depotTestResult: String? = null,
  val isTestingDepot: Boolean = false,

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

  private fun isSystemAdmin(role: UserRole?): Boolean =
    role == UserRole.SYSTEMADMIN

  private fun isPowerAdmin(role: UserRole?): Boolean =
    role == UserRole.POWERADMIN

  private fun canManageDepots(role: UserRole?): Boolean =
    role == UserRole.SYSTEMADMIN || role == UserRole.POWERADMIN

  private fun canManageDepotOps(role: UserRole?): Boolean =
    role == UserRole.ADMIN || role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN

  private fun visibleDepotsFor(user: AppUser, allDepots: List<DepotConfig>): List<DepotConfig> = when (user.role) {
    UserRole.SYSTEMADMIN -> allDepots
    UserRole.POWERADMIN -> allDepots.filter { it.companyId.equals(user.companyId, ignoreCase = true) }
    else -> {
      val exact = allDepots.filter {
        (user.depotId.isNotBlank() && it.id.equals(user.depotId, ignoreCase = true)) ||
          (user.depotId.isBlank() && user.depot.isNotBlank() && it.name.equals(user.depot, ignoreCase = true))
      }
      if (exact.isNotEmpty()) exact else allDepots.filter { it.isDefault }.take(1)
    }
  }

  private fun resolveCompanyForDepot(depot: DepotConfig, companies: List<CompanyConfig>): CompanyConfig =
    companies.firstOrNull { it.id.equals(depot.companyId, ignoreCase = true) }
      ?: companies.firstOrNull { it.isDefault }
      ?: FirebaseConfig.defaultCompany()

  private fun syncPrintBrand(company: CompanyConfig, depot: DepotConfig) {
    PrintHelper.setActiveBrand(
      PrintHelper.PrintBrand(
        companyName = company.name,
        companyAddress = company.address,
        companyPhone = company.phone,
        companyLogo = company.logo,
        depotName = depot.name,
        depotAddress = depot.address,
        depotPhone = depot.phone,
      )
    )
  }

  private fun resolveDepotForUser(user: AppUser, depots: List<DepotConfig>): DepotConfig {
    val list = visibleDepotsFor(user, depots).ifEmpty { listOf(FirebaseConfig.defaultDepot()) }
    val assigned = list.firstOrNull { user.depotId.isNotBlank() && it.id.equals(user.depotId, ignoreCase = true) }
      ?: list.firstOrNull { user.depot.isNotBlank() && it.name.equals(user.depot, ignoreCase = true) }
    return if (canManageDepots(user.role)) {
      if (sessionManager.hasSavedActiveDepot()) {
        val savedId = sessionManager.loadActiveDepotId()
        list.firstOrNull { it.id == savedId && it.isActive }
          ?: assigned
          ?: list.firstOrNull { it.isDefault }
          ?: list.first()
      } else {
        assigned
          ?: list.firstOrNull { it.isDefault }
          ?: list.first()
      }
    } else {
      // DIC (ADMIN), RSM (SUPERADMIN), DA (USER) are strictly locked to their single assigned depot
      assigned
        ?: list.first()
    }
  }

  private fun restoreSession() {
    viewModelScope.launch {
      val saved = sessionManager.loadUser()
      if (saved != null) {
        val companies = repo.fetchCompanies().getOrDefault(listOf(FirebaseConfig.defaultCompany()))
        val allDepots = repo.fetchDepots().getOrDefault(listOf(FirebaseConfig.defaultDepot()))
        val resolved = resolveDepotForUser(saved, allDepots)
        val activeComp = resolveCompanyForDepot(resolved, companies)
        val compFilter = if (saved.role == UserRole.POWERADMIN && saved.companyId.isNotBlank()) saved.companyId else activeComp.id
        repo.setActiveDatabase(resolved, allDepots)
        syncPrintBrand(activeComp, resolved)
        val active = repo.checkUserStillActive(saved.key)
        if (!active) {
          client.resetToMaster()
          repo.clearDepotCaches()
          sessionManager.clearUser()
          _uiState.update {
            it.copy(
              isCheckingSession = false,
              currentUser = null,
              companies = companies,
              depots = allDepots,
              activeDepot = FirebaseConfig.defaultDepot(),
              loginError = "Your account has been deactivated.",
            )
          }
          return@launch
        }
        val isOffice = saved.role != UserRole.USER
        _uiState.update {
          it.copy(
            isCheckingSession = false,
            currentUser = saved,
            companies = companies,
            activeCompany = activeComp,
            selectedCompanyFilterId = compFilter,
            depots = allDepots,
            activeDepot = resolved,
            selectedDepotFilterId = resolved.id,
            activeSuite = if (isOffice) AppSuite.DASHBOARD else AppSuite.DELIVERY,
            activeTab = if (isOffice) AppTab.ACCU_DASHBOARD else AppTab.DELIVERY_DASHBOARD,
          )
        }
        onAuthenticated(saved, allDepots, companies)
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

  private fun onAuthenticated(
    user: AppUser,
    preloadedDepots: List<DepotConfig>? = null,
    preloadedCompanies: List<CompanyConfig>? = null,
  ) {
    viewModelScope.launch {
      val companies = preloadedCompanies ?: repo.fetchCompanies().getOrDefault(listOf(FirebaseConfig.defaultCompany()))
      val depots = preloadedDepots ?: repo.fetchDepots().getOrDefault(listOf(FirebaseConfig.defaultDepot()))
      val resolved = resolveDepotForUser(user, depots)
      val activeComp = resolveCompanyForDepot(resolved, companies)
      val compFilter = if (user.role == UserRole.POWERADMIN && user.companyId.isNotBlank()) user.companyId else activeComp.id
      val targetScope = repo.scopePrefixForDepot(resolved, depots)
      val switched = _uiState.value.activeDepot.id != resolved.id ||
        client.activeBaseUrl != resolved.databaseUrl ||
        client.depotScopePrefix != targetScope
      if (switched) {
        repo.clearDepotCaches()
      }
      repo.setActiveDatabase(resolved, depots)
      syncPrintBrand(activeComp, resolved)
      _uiState.update { st ->
        st.copy(
          companies = companies,
          activeCompany = activeComp,
          selectedCompanyFilterId = compFilter,
          depots = depots,
          activeDepot = resolved,
          selectedDepotFilterId = resolved.id,
          users = if (switched) emptyList() else st.users,
          depotUsers = if (switched) emptyList() else st.depotUsers,
          onlineUsers = if (switched) emptyList() else st.onlineUsers,
          bills = if (switched) emptyList() else st.bills,
          ious = if (switched) emptyList() else st.ious,
          allIous = if (switched) emptyList() else st.allIous,
          topSheets = if (switched) emptyList() else st.topSheets,
          lunchBills = if (switched) emptyList() else st.lunchBills,
          cleaningBills = if (switched) emptyList() else st.cleaningBills,
          dinnerBills = if (switched) emptyList() else st.dinnerBills,
          hsabBills = if (switched) emptyList() else st.hsabBills,
          convBills = if (switched) emptyList() else st.convBills,
          convIous = if (switched) emptyList() else st.convIous,
          convLocations = if (switched) emptyList() else st.convLocations,
          banks = if (switched) emptyList() else st.banks,
          bankDeposits = if (switched) emptyList() else st.bankDeposits,
          depotCategories = if (switched) emptyList() else st.depotCategories,
          depotParticulars = if (switched) emptyList() else st.depotParticulars,
          depotBills = if (switched) emptyList() else st.depotBills,
          attendanceRecords = if (switched) emptyList() else st.attendanceRecords,
          transportBills = if (switched) emptyList() else st.transportBills,
          damageRepackings = if (switched) emptyList() else st.damageRepackings,
          dccApplications = if (switched) emptyList() else st.dccApplications,
          doctorHonorariums = if (switched) emptyList() else st.doctorHonorariums,
          attConfig = if (switched) AttConfig() else st.attConfig,
          attStaff = if (switched) emptyList() else st.attStaff,
          attUserImages = if (switched) emptyMap() else st.attUserImages,
          attHolidays = if (switched) emptyList() else st.attHolidays,
          attSignatures = if (switched) emptyMap() else st.attSignatures,
          attByDate = if (switched) emptyMap() else st.attByDate,
          dmgProducts = if (switched) emptyList() else st.dmgProducts,
          dmgReasons = if (switched) emptyList() else st.dmgReasons,
          dmgRefR = if (switched) 0 else st.dmgRefR,
          dmgRefD = if (switched) 0 else st.dmgRefD,
          dmgHistory = if (switched) emptyList() else st.dmgHistory,
          dmgSignatures = if (switched) DmgSignatures() else st.dmgSignatures,
          dccForms = if (switched) emptyList() else st.dccForms,
          dccApplicants = if (switched) emptyList() else st.dccApplicants,
          dccAmList = if (switched) emptyList() else st.dccAmList,
          dccRsmList = if (switched) emptyList() else st.dccRsmList,
          dccUsers = if (switched) emptyList() else st.dccUsers,
          honDoctors = if (switched) emptyList() else st.honDoctors,
          honMpos = if (switched) emptyList() else st.honMpos,
          honPayOrders = if (switched) emptyList() else st.honPayOrders,
          honMpoSalesByMonth = if (switched) emptyMap() else st.honMpoSalesByMonth,
          honSalesWiseByMonth = if (switched) emptyMap() else st.honSalesWiseByMonth,
          honHoldupsByMonth = if (switched) emptyMap() else st.honHoldupsByMonth,
          honAreas = if (switched) emptyList() else st.honAreas,
          honSettings = if (switched) HonSettings() else st.honSettings,
          editingBill = if (switched) null else st.editingBill,
          prefillIou = if (switched) null else st.prefillIou,
          editingIou = if (switched) null else st.editingIou,
          editingDinner = if (switched) null else st.editingDinner,
          editingHsab = if (switched) null else st.editingHsab,
          deletePreview = if (switched) emptyList() else st.deletePreview,
        )
      }
      repo.setOnlinePresence(user)
      loadUsersForDepot(resolved)
      refreshAll()
      loadHolidaysForYear(Formatters.currentMonthIso().substringBefore("-").toIntOrNull() ?: 2026)
      startRealtimePolling()
    }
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
    val attModRes = repo.fetchAttModuleData()
    val dmgModRes = repo.fetchDmgModuleData()
    val dccModRes = repo.fetchDccModuleData()
    val honModRes = repo.fetchHonModuleData()
    val anyOk = billsRes.isSuccess || iousRes.isSuccess || lunchRes.isSuccess || attModRes.isSuccess
    _uiState.update { st ->
      val attSnap = attModRes.getOrNull()
      val dmgSnap = dmgModRes.getOrNull()
      val dccSnap = dccModRes.getOrNull()
      val honSnap = honModRes.getOrNull()
      st.copy(
        syncState = if (anyOk) SyncState.SYNCED else SyncState.OFFLINE,
        bills = billsRes.getOrDefault(st.bills),
        ious = iousRes.getOrDefault(st.ious),
        onlineUsers = onlineRes.getOrDefault(st.onlineUsers),
        lunchBills = lunchRes.getOrDefault(st.lunchBills),
        cleaningBills = cleanRes.getOrDefault(st.cleaningBills),
        dinnerBills = dinnerRes.getOrDefault(st.dinnerBills),
        hsabBills = hsabRes.getOrDefault(st.hsabBills),
        attConfig = attSnap?.config ?: st.attConfig,
        attStaff = attSnap?.staff ?: st.attStaff,
        attUserImages = attSnap?.userImages ?: st.attUserImages,
        attHolidays = attSnap?.holidays ?: st.attHolidays,
        attSignatures = attSnap?.signatures ?: st.attSignatures,
        attByDate = attSnap?.attByDate ?: st.attByDate,
        dmgProducts = dmgSnap?.products ?: st.dmgProducts,
        dmgReasons = dmgSnap?.reasons ?: st.dmgReasons,
        dmgRefR = dmgSnap?.refR ?: st.dmgRefR,
        dmgRefD = dmgSnap?.refD ?: st.dmgRefD,
        dmgHistory = dmgSnap?.history ?: st.dmgHistory,
        dmgSignatures = dmgSnap?.signatures ?: st.dmgSignatures,
        dccForms = dccSnap?.forms ?: st.dccForms,
        dccApplicants = dccSnap?.applicants ?: st.dccApplicants,
        dccAmList = dccSnap?.amList ?: st.dccAmList,
        dccRsmList = dccSnap?.rsmList ?: st.dccRsmList,
        dccUsers = dccSnap?.users ?: st.dccUsers,
        honDoctors = honSnap?.doctors ?: st.honDoctors,
        honMpos = honSnap?.mpos ?: st.honMpos,
        honPayOrders = honSnap?.payOrders ?: st.honPayOrders,
        honMpoSalesByMonth = honSnap?.mpoSalesByMonth ?: st.honMpoSalesByMonth,
        honSalesWiseByMonth = honSnap?.salesWiseByMonth ?: st.honSalesWiseByMonth,
        honHoldupsByMonth = honSnap?.holdupsByMonth ?: st.honHoldupsByMonth,
        honAreas = honSnap?.areas ?: st.honAreas,
        honSettings = honSnap?.settings ?: st.honSettings,
      )
    }
  }

  fun refreshAll() {
    viewModelScope.launch {
      _uiState.update { it.copy(syncState = SyncState.CONNECTING) }
      val month = _uiState.value.globalMonth
      val companiesRes = repo.fetchCompanies()
      val depotsRes = repo.fetchDepots()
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
      val convBillsRes = repo.fetchConvBills()
      val convIousRes = repo.fetchConvIous()
      val convLocRes = repo.fetchConvLocations()
      val banksRes = repo.fetchBanks()
      val bankDepRes = repo.fetchBankDeposits()
      val depCatRes = repo.fetchDepotCategories()
      val depPartRes = repo.fetchDepotParticulars()
      val depBillsRes = repo.fetchDepotBills()
      val attRes = repo.fetchAttendanceRecords()
      val transRes = repo.fetchTransportBills()
      val dmgRes = repo.fetchDamageRepackings()
      val dccRes = repo.fetchDccApplications()
      val honRes = repo.fetchDoctorHonorariums()
      val attModRes = repo.fetchAttModuleData()
      val dmgModRes = repo.fetchDmgModuleData()
      val dccModRes = repo.fetchDccModuleData()
      val honModRes = repo.fetchHonModuleData()
      val allDepots = depotsRes.getOrDefault(_uiState.value.depots)
      val curUser = _uiState.value.currentUser
      val filterDepot = if (curUser != null && canManageDepots(curUser.role)) {
        val allowed = visibleDepotsFor(curUser, allDepots)
        allowed.firstOrNull { it.id == _uiState.value.selectedDepotFilterId }
          ?: _uiState.value.activeDepot
      } else {
        _uiState.value.activeDepot
      }
      val depotUsersRes = repo.fetchUsersForDepot(filterDepot, allDepots)
      val anyOk = billsRes.isSuccess || iousRes.isSuccess || usersRes.isSuccess || lunchRes.isSuccess || depotsRes.isSuccess || attModRes.isSuccess
      _uiState.update { st ->
        val updatedCompanies = companiesRes.getOrDefault(st.companies)
        val updatedDepots = depotsRes.getOrDefault(st.depots)
        val refreshedActive = updatedDepots.firstOrNull { it.id == st.activeDepot.id } ?: st.activeDepot
        val refreshedComp = resolveCompanyForDepot(refreshedActive, updatedCompanies)
        syncPrintBrand(refreshedComp, refreshedActive)
        val attSnap = attModRes.getOrNull()
        val dmgSnap = dmgModRes.getOrNull()
        val dccSnap = dccModRes.getOrNull()
        val honSnap = honModRes.getOrNull()
        st.copy(
          syncState = if (anyOk) SyncState.SYNCED else SyncState.OFFLINE,
          companies = updatedCompanies,
          activeCompany = refreshedComp,
          depots = updatedDepots,
          activeDepot = refreshedActive,
          depotUsers = depotUsersRes.getOrDefault(st.depotUsers),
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
          convBills = convBillsRes.getOrDefault(st.convBills),
          convIous = convIousRes.getOrDefault(st.convIous),
          convLocations = convLocRes.getOrDefault(st.convLocations),
          banks = banksRes.getOrDefault(st.banks),
          bankDeposits = bankDepRes.getOrDefault(st.bankDeposits),
          depotCategories = depCatRes.getOrDefault(st.depotCategories),
          depotParticulars = depPartRes.getOrDefault(st.depotParticulars),
          depotBills = depBillsRes.getOrDefault(st.depotBills),
          attendanceRecords = attRes.getOrDefault(st.attendanceRecords),
          transportBills = transRes.getOrDefault(st.transportBills),
          damageRepackings = dmgRes.getOrDefault(st.damageRepackings),
          dccApplications = dccRes.getOrDefault(st.dccApplications),
          doctorHonorariums = honRes.getOrDefault(st.doctorHonorariums),
          attConfig = attSnap?.config ?: st.attConfig,
          attStaff = attSnap?.staff ?: st.attStaff,
          attUserImages = attSnap?.userImages ?: st.attUserImages,
          attHolidays = attSnap?.holidays ?: st.attHolidays,
          attSignatures = attSnap?.signatures ?: st.attSignatures,
          attByDate = attSnap?.attByDate ?: st.attByDate,
          dmgProducts = dmgSnap?.products ?: st.dmgProducts,
          dmgReasons = dmgSnap?.reasons ?: st.dmgReasons,
          dmgRefR = dmgSnap?.refR ?: st.dmgRefR,
          dmgRefD = dmgSnap?.refD ?: st.dmgRefD,
          dmgHistory = dmgSnap?.history ?: st.dmgHistory,
          dmgSignatures = dmgSnap?.signatures ?: st.dmgSignatures,
          dccForms = dccSnap?.forms ?: st.dccForms,
          dccApplicants = dccSnap?.applicants ?: st.dccApplicants,
          dccAmList = dccSnap?.amList ?: st.dccAmList,
          dccRsmList = dccSnap?.rsmList ?: st.dccRsmList,
          dccUsers = dccSnap?.users ?: st.dccUsers,
          honDoctors = honSnap?.doctors ?: st.honDoctors,
          honMpos = honSnap?.mpos ?: st.honMpos,
          honPayOrders = honSnap?.payOrders ?: st.honPayOrders,
          honMpoSalesByMonth = honSnap?.mpoSalesByMonth ?: st.honMpoSalesByMonth,
          honSalesWiseByMonth = honSnap?.salesWiseByMonth ?: st.honSalesWiseByMonth,
          honHoldupsByMonth = honSnap?.holdupsByMonth ?: st.honHoldupsByMonth,
          honAreas = honSnap?.areas ?: st.honAreas,
          honSettings = honSnap?.settings ?: st.honSettings,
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
          val u = res.getOrThrow()
          val isOffice = u.role != UserRole.USER
          st.copy(
            isBusy = false,
            currentUser = u,
            loginLookup = LoginLookupState(),
            loginError = null,
            activeSuite = if (isOffice) AppSuite.DASHBOARD else AppSuite.DELIVERY,
            activeTab = if (isOffice) AppTab.ACCU_DASHBOARD else AppTab.DELIVERY_DASHBOARD,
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
      client.resetToMaster()
      repo.clearDepotCaches()
      sessionManager.clearUser()
      _uiState.value = AppUiState(isCheckingSession = false, syncState = SyncState.SYNCED)
    }
  }

  // ---- MULTI-COMPANY, MULTI-DEPOT & SETTING ----

  fun setSelectedCompanyFilter(companyId: String) {
    val cur = _uiState.value.currentUser ?: return
    val targetCompId = if (isSystemAdmin(cur.role)) companyId else cur.companyId.ifBlank { _uiState.value.activeCompany.id }
    val compDepots = _uiState.value.depots.filter { it.companyId.equals(targetCompId, ignoreCase = true) }
    val nextDepotId = compDepots.firstOrNull()?.id ?: _uiState.value.activeDepot.id
    _uiState.update {
      it.copy(
        selectedCompanyFilterId = targetCompId,
        selectedDepotFilterId = nextDepotId,
        depotUsers = emptyList(),
      )
    }
    compDepots.firstOrNull()?.let { loadUsersForDepot(it) }
  }

  fun saveCompany(company: CompanyConfig, powerAdminPassword: String, isEditing: Boolean) {
    val cur = _uiState.value.currentUser ?: return
    if (!isSystemAdmin(cur.role)) {
      notifyErr(SecurityException("Only System Admin can create or edit companies"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveCompany(company, powerAdminPassword, isEditing)
      if (res.isSuccess) {
        val saved = res.getOrThrow()
        val companies = repo.fetchCompanies().getOrDefault(_uiState.value.companies)
        val refreshedActive = resolveCompanyForDepot(_uiState.value.activeDepot, companies)
        syncPrintBrand(refreshedActive, _uiState.value.activeDepot)
        _uiState.update { st ->
          st.copy(
            isBusy = false,
            companies = companies,
            activeCompany = refreshedActive,
            selectedCompanyFilterId = saved.id,
            message = if (isEditing) "Company \"${saved.name}\" updated" else "Company \"${saved.name}\" & Power Admin created",
          )
        }
      } else {
        notifyErr(res.exceptionOrNull(), "Failed to save company")
      }
    }
  }

  fun deleteCompany(company: CompanyConfig) {
    val cur = _uiState.value.currentUser ?: return
    if (!isSystemAdmin(cur.role)) {
      notifyErr(SecurityException("Only System Admin can delete companies"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.deleteCompany(company)
      if (res.isSuccess) {
        val companies = repo.fetchCompanies().getOrDefault(listOf(FirebaseConfig.defaultCompany()))
        val fallbackComp = companies.firstOrNull { it.isDefault } ?: FirebaseConfig.defaultCompany()
        _uiState.update { st ->
          st.copy(
            isBusy = false,
            companies = companies,
            selectedCompanyFilterId = if (st.selectedCompanyFilterId == company.id) fallbackComp.id else st.selectedCompanyFilterId,
            message = "Company \"${company.name}\" deleted",
          )
        }
      } else {
        notifyErr(res.exceptionOrNull(), "Failed to delete company")
      }
    }
  }

  fun selectActiveDepot(depot: DepotConfig) {
    val cur = _uiState.value.currentUser ?: return
    if (!canManageDepots(cur.role)) {
      notifyErr(SecurityException("Depot switching is restricted. You can only view your assigned depot."))
      return
    }
    if (isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) {
      notifyErr(SecurityException("Power Admin can only access depots of their own company."))
      return
    }
    viewModelScope.launch {
      val allDepots = _uiState.value.depots
      val activeComp = resolveCompanyForDepot(depot, _uiState.value.companies)
      repo.removeOnlinePresence(cur.key)
      repo.clearDepotCaches()
      repo.setActiveDatabase(depot, allDepots)
      syncPrintBrand(activeComp, depot)
      _uiState.update { st ->
        st.copy(
          activeCompany = activeComp,
          activeDepot = depot,
          selectedDepotFilterId = depot.id,
          users = emptyList(),
          depotUsers = emptyList(),
          onlineUsers = emptyList(),
          bills = emptyList(),
          ious = emptyList(),
          allIous = emptyList(),
          topSheets = emptyList(),
          lunchBills = emptyList(),
          cleaningBills = emptyList(),
          dinnerBills = emptyList(),
          hsabBills = emptyList(),
          convBills = emptyList(),
          convIous = emptyList(),
          convLocations = emptyList(),
          banks = emptyList(),
          bankDeposits = emptyList(),
          depotCategories = emptyList(),
          depotParticulars = emptyList(),
          depotBills = emptyList(),
          attendanceRecords = emptyList(),
          transportBills = emptyList(),
          damageRepackings = emptyList(),
          dccApplications = emptyList(),
          doctorHonorariums = emptyList(),
          attConfig = AttConfig(),
          attStaff = emptyList(),
          attUserImages = emptyMap(),
          attHolidays = emptyList(),
          attSignatures = emptyMap(),
          attByDate = emptyMap(),
          dmgProducts = emptyList(),
          dmgReasons = emptyList(),
          dmgRefR = 0,
          dmgRefD = 0,
          dmgHistory = emptyList(),
          dmgSignatures = DmgSignatures(),
          dccForms = emptyList(),
          dccApplicants = emptyList(),
          dccAmList = emptyList(),
          dccRsmList = emptyList(),
          dccUsers = emptyList(),
          honDoctors = emptyList(),
          honMpos = emptyList(),
          honPayOrders = emptyList(),
          honMpoSalesByMonth = emptyMap(),
          honSalesWiseByMonth = emptyMap(),
          honHoldupsByMonth = emptyMap(),
          honAreas = emptyList(),
          honSettings = HonSettings(),
          editingBill = null,
          prefillIou = null,
          editingIou = null,
          editingDinner = null,
          editingHsab = null,
          deletePreview = emptyList(),
          syncState = SyncState.CONNECTING,
          message = "Switched to ${depot.name} Depot (${activeComp.name})",
        )
      }
      repo.setOnlinePresence(cur)
      loadUsersForDepot(depot)
      refreshAll()
    }
  }

  fun saveDepot(depot: DepotConfig, isEditing: Boolean, activateAfter: Boolean = false) {
    val cur = _uiState.value.currentUser ?: return
    if (!canManageDepots(cur.role)) {
      notifyErr(SecurityException("Only System Admin or Power Admin can manage depot databases"))
      return
    }
    val enforcedCompanyId = if (isPowerAdmin(cur.role)) cur.companyId else depot.companyId
    val companyObj = _uiState.value.companies.firstOrNull { it.id.equals(enforcedCompanyId, ignoreCase = true) }
    val resolvedUrl = depot.databaseUrl.ifBlank { companyObj?.databaseUrl.orEmpty() }
    val finalDepot = depot.copy(
      companyId = enforcedCompanyId.ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID },
      databaseUrl = resolvedUrl,
      attendanceDbUrl = depot.attendanceDbUrl.ifBlank { companyObj?.attendanceDbUrl.orEmpty() },
      damageDbUrl = depot.damageDbUrl.ifBlank { companyObj?.damageDbUrl.orEmpty() },
      dccDbUrl = depot.dccDbUrl.ifBlank { companyObj?.dccDbUrl.orEmpty() },
      honorariumDbUrl = depot.honorariumDbUrl.ifBlank { companyObj?.honorariumDbUrl.orEmpty() },
    )
    if (isPowerAdmin(cur.role) && isEditing) {
      val existing = _uiState.value.depots.firstOrNull { it.id == depot.id }
      if (existing != null && !existing.companyId.equals(cur.companyId, ignoreCase = true)) {
        notifyErr(SecurityException("Cannot modify a depot from another company"))
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDepot(finalDepot, isEditing)
      if (res.isSuccess) {
        val saved = res.getOrThrow()
        val updatedDepots = repo.fetchDepots().getOrDefault(_uiState.value.depots)
        val wasActive = _uiState.value.activeDepot.id == saved.id
        val shouldActivate = activateAfter || wasActive
        val comp = resolveCompanyForDepot(saved, _uiState.value.companies)
        _uiState.update { st ->
          st.copy(
            isBusy = false,
            depots = updatedDepots,
            activeDepot = if (shouldActivate) saved else st.activeDepot,
            activeCompany = if (shouldActivate) comp else st.activeCompany,
            message = if (isEditing) "Depot \"${saved.name}\" updated" else "Depot \"${saved.name}\" created under ${comp.name}",
          )
        }
        if (shouldActivate) {
          syncPrintBrand(comp, saved)
          if (activateAfter && !wasActive) {
            selectActiveDepot(saved)
          } else {
            repo.setActiveDatabase(saved, updatedDepots)
            refreshAll()
          }
        }
      } else {
        notifyErr(res.exceptionOrNull(), "Failed to save depot")
      }
    }
  }

  fun deleteDepot(depot: DepotConfig) {
    val cur = _uiState.value.currentUser ?: return
    if (!canManageDepots(cur.role)) {
      notifyErr(SecurityException("Only System Admin or Power Admin can delete depot databases"))
      return
    }
    if (isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) {
      notifyErr(SecurityException("Cannot delete a depot from another company"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.deleteDepot(depot)
      if (res.isSuccess) {
        val updatedDepots = repo.fetchDepots().getOrDefault(listOf(FirebaseConfig.defaultDepot()))
        val needFallback = _uiState.value.activeDepot.id == depot.id
        val fallbackPool = visibleDepotsFor(cur, updatedDepots)
        val fallback = fallbackPool.firstOrNull { it.isDefault } ?: fallbackPool.firstOrNull() ?: FirebaseConfig.defaultDepot()
        _uiState.update { st ->
          st.copy(
            isBusy = false,
            depots = updatedDepots,
            selectedDepotFilterId = if (st.selectedDepotFilterId == depot.id) fallback.id else st.selectedDepotFilterId,
            message = "Depot \"${depot.name}\" deleted",
          )
        }
        if (needFallback) {
          selectActiveDepot(fallback)
        }
      } else {
        notifyErr(res.exceptionOrNull(), "Failed to delete depot")
      }
    }
  }

  fun testDepotConnection(url: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isTestingDepot = true, depotTestResult = null) }
      val res = repo.testDepotConnection(url)
      val msg = if (res.isSuccess && res.getOrDefault(false)) {
        "Connected successfully"
      } else {
        val err = res.exceptionOrNull()?.message ?: "Unreachable or invalid RTDB URL"
        "Connection failed: $err"
      }
      _uiState.update { it.copy(isTestingDepot = false, depotTestResult = msg) }
    }
  }

  fun clearDepotTestResult() = _uiState.update { it.copy(depotTestResult = null) }

  fun setDepotUserFilter(depotId: String) {
    val cur = _uiState.value.currentUser ?: return
    val allowedDepots = visibleDepotsFor(cur, _uiState.value.depots)
    val depot = if (canManageDepots(cur.role)) {
      allowedDepots.firstOrNull { it.id == depotId } ?: _uiState.value.activeDepot
    } else {
      _uiState.value.activeDepot
    }
    _uiState.update { it.copy(selectedDepotFilterId = depot.id, depotUsers = emptyList()) }
    loadUsersForDepot(depot)
  }

  fun loadUsersForDepot(depot: DepotConfig) {
    val cur = _uiState.value.currentUser
    if (cur != null && !canManageDepots(cur.role) && depot.id != _uiState.value.activeDepot.id) return
    if (cur != null && isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) return
    viewModelScope.launch {
      val res = repo.fetchUsersForDepot(depot, _uiState.value.depots)
      if (res.isSuccess) {
        _uiState.update { st ->
          if (st.selectedDepotFilterId == depot.id) st.copy(depotUsers = res.getOrThrow()) else st
        }
      }
    }
  }

  fun saveUserForDepot(
    depot: DepotConfig,
    existingKey: String?,
    userId: String,
    name: String,
    phone: String,
    username: String,
    email: String,
    password: String,
    role: UserRole,
    photoUrl: String,
  ) {
    val cur = _uiState.value.currentUser ?: return
    val targetDepot = if (canManageDepots(cur.role)) {
      if (isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) {
        notifyErr(SecurityException("Cannot manage users outside your company"))
        return
      }
      depot
    } else {
      _uiState.value.activeDepot
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveUserForDepot(targetDepot, existingKey, userId, name, phone, username, email, password, role, photoUrl, _uiState.value.depots)
      if (res.isSuccess) {
        notifyOk(if (existingKey == null) "User created in ${targetDepot.name}" else "User updated in ${targetDepot.name}")
        loadUsersForDepot(targetDepot)
        if (targetDepot.id == _uiState.value.activeDepot.id) refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleUserActiveForDepot(depot: DepotConfig, user: AppUser) {
    val cur = _uiState.value.currentUser ?: return
    val targetDepot = if (canManageDepots(cur.role)) {
      if (isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) return
      depot
    } else {
      _uiState.value.activeDepot
    }
    viewModelScope.launch {
      val res = repo.toggleUserActiveForDepot(targetDepot, user.key, !user.isActive, _uiState.value.depots)
      if (res.isSuccess) {
        notifyOk(if (user.isActive) "${user.name} deactivated" else "${user.name} activated")
        loadUsersForDepot(targetDepot)
        if (targetDepot.id == _uiState.value.activeDepot.id) refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteUserForDepot(depot: DepotConfig, user: AppUser) {
    val cur = _uiState.value.currentUser ?: return
    val targetDepot = if (canManageDepots(cur.role)) {
      if (isPowerAdmin(cur.role) && !depot.companyId.equals(cur.companyId, ignoreCase = true)) return
      depot
    } else {
      _uiState.value.activeDepot
    }
    viewModelScope.launch {
      val res = repo.deleteUserForDepot(targetDepot, user.key, _uiState.value.depots)
      if (res.isSuccess) {
        notifyOk("User removed from ${targetDepot.name}")
        loadUsersForDepot(targetDepot)
        if (targetDepot.id == _uiState.value.activeDepot.id) refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- NAVIGATION & FILTER ----

  fun switchSuite(suite: AppSuite) {
    val defaultTab = when (suite) {
      AppSuite.DASHBOARD -> AppTab.ACCU_DASHBOARD
      AppSuite.ATTENDANCE -> AppTab.ATTENDANCE_MAIN
      AppSuite.DELIVERY -> AppTab.DELIVERY_DASHBOARD
      AppSuite.OFFICE -> AppTab.OFFICE_DASHBOARD
      AppSuite.CONVEYANCE -> AppTab.CONV_ENTRY
      AppSuite.BANK -> AppTab.BANK_DASHBOARD
      AppSuite.DEPOT -> AppTab.DEPOT_OVERVIEW
      AppSuite.TRANSPORT -> AppTab.TRANSPORT_MAIN
      AppSuite.DAMAGE -> AppTab.DAMAGE_MAIN
      AppSuite.DCC -> AppTab.DCC_MAIN
      AppSuite.HONORARIUM -> AppTab.HONORARIUM_MAIN
      AppSuite.SETTING -> AppTab.DEPOT_SETTINGS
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
    when (user.role) {
      UserRole.USER -> {
        notifyErr(SecurityException("Delivery Assistants cannot check bills"))
        return
      }
      UserRole.ADMIN -> if (bill.status != "red") {
        notifyErr(SecurityException("DIC can only check pending (red) bills"))
        return
      }
      UserRole.SUPERADMIN -> if (bill.status != "orange") {
        notifyErr(SecurityException("RSM can only recheck bills already checked by DIC"))
        return
      }
      UserRole.POWERADMIN, UserRole.SYSTEMADMIN -> if (bill.status != "red" && bill.status != "orange") {
        notifyErr(SecurityException("Only pending or checked bills can be updated here"))
        return
      }
    }
    val isRecheck = user.role == UserRole.SUPERADMIN || ((user.role == UserRole.POWERADMIN || user.role == UserRole.SYSTEMADMIN) && bill.status == "orange")
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDeduction(
        bill,
        updatedExpenses,
        remarks,
        user.name,
        isRecheck,
      )
      if (res.isSuccess) {
        notifyOk(if (isRecheck) "Recheck & deduction saved" else "Checking & deduction saved")
        refreshAll()
      } else notifyErr(res.exceptionOrNull())
    }
  }

  fun approveBill(bill: DeliveryBill) {
    val user = _uiState.value.currentUser ?: return
    if (user.role != UserRole.SUPERADMIN && user.role != UserRole.POWERADMIN && user.role != UserRole.SYSTEMADMIN) {
      notifyErr(SecurityException("DIC cannot approve bills. Only RSM can approve checked bills."))
      return
    }
    if (bill.status != "orange") {
      notifyErr(SecurityException("Only checked bills can be approved."))
      return
    }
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

  // ---- CONVEYANCE BILL ----

  fun saveConvBill(b: ConvBill, prevIouId: String? = null) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveConvBill(b, prevIouId)
      if (res.isSuccess) { notifyOk(if (b.id.isBlank()) "Conveyance bill saved" else "Conveyance bill updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteConvBill(b: ConvBill) {
    viewModelScope.launch {
      val res = repo.deleteConvBill(b)
      if (res.isSuccess) { notifyOk("Conveyance bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveConvIou(item: ConvIou) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveConvIou(item)
      if (res.isSuccess) { notifyOk(if (item.id.isBlank()) "Conveyance IOU saved" else "Conveyance IOU updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteConvIou(id: String) {
    viewModelScope.launch {
      val res = repo.deleteConvIou(id)
      if (res.isSuccess) { notifyOk("Conveyance IOU deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveConvLocation(name: String) {
    viewModelScope.launch {
      val res = repo.saveConvLocation(name)
      if (res.isSuccess) { notifyOk("Location added"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteConvLocation(id: String) {
    viewModelScope.launch {
      val res = repo.deleteConvLocation(id)
      if (res.isSuccess) { notifyOk("Location deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- BANK DEPOSIT ----

  fun saveBank(b: BankItem) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) {
      notifyErr(SecurityException("Only Admin (DIC), Power Admin, or System Admin can manage banks"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveBank(b)
      if (res.isSuccess) { notifyOk(if (b.id.isBlank()) "Bank added" else "Bank updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleBankActive(bank: BankItem) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.toggleBankActive(bank.id, !bank.isActive)
      if (res.isSuccess) { notifyOk(if (bank.isActive) "${bank.name} disabled" else "${bank.name} enabled"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteBank(id: String) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.deleteBank(id)
      if (res.isSuccess) { notifyOk("Bank deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveBankDeposit(d: BankDeposit) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) {
      notifyErr(SecurityException("Only Admin (DIC), Power Admin, or System Admin can save deposits"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveBankDeposit(d)
      if (res.isSuccess) { notifyOk(if (d.id.isBlank()) "Deposit saved" else "Deposit updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteBankDeposit(id: String) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.deleteBankDeposit(id)
      if (res.isSuccess) { notifyOk("Deposit deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- DEPOT BILL ----

  fun saveDepotBill(b: DepotBillItem) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) {
      notifyErr(SecurityException("Only Admin (DIC), Power Admin, or System Admin can save depot bills"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDepotBill(b)
      if (res.isSuccess) { notifyOk(if (b.id.isBlank()) "Depot bill saved" else "Depot bill updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleDepotBillCheck(b: DepotBillItem) {
    val cur = _uiState.value.currentUser ?: return
    if (cur.role != UserRole.SUPERADMIN && cur.role != UserRole.POWERADMIN && cur.role != UserRole.SYSTEMADMIN) {
      notifyErr(SecurityException("Only RSM, Power Admin, or System Admin can re-check depot bills"))
      return
    }
    viewModelScope.launch {
      val res = repo.toggleDepotBillCheck(b.id, !b.checked, cur.key, cur.name)
      if (res.isSuccess) { notifyOk(if (!b.checked) "Bill marked checked" else "Check cleared"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDepotBill(id: String) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.deleteDepotBill(id)
      if (res.isSuccess) { notifyOk("Depot bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDepotParticular(name: String, category: String) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.saveDepotParticular(name, category)
      if (res.isSuccess) { notifyOk("Particular added"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDepotParticular(id: String) {
    val role = _uiState.value.currentUser?.role
    if (!canManageDepotOps(role)) return
    viewModelScope.launch {
      val res = repo.deleteDepotParticular(id)
      if (res.isSuccess) { notifyOk("Particular deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- ACCUDESK OPERATIONS MODULES ----

  fun saveAttendance(r: AttendanceRecord) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveAttendance(r.copy(markedBy = cur.name))
      if (res.isSuccess) { notifyOk(if (r.id.isBlank()) "Attendance saved" else "Attendance updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun markAllStaffPresentToday(dateIso: String) {
    val cur = _uiState.value.currentUser ?: return
    val staff = _uiState.value.users.filter { it.isActive && it.name.isNotBlank() }
    if (staff.isEmpty()) {
      notifyErr(IllegalStateException("No active staff found in Depot Users"))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val existing = _uiState.value.attendanceRecords.filter { it.date == dateIso }.map { it.staffName }.toSet()
      var added = 0
      staff.forEach { u ->
        if (!existing.contains(u.name)) {
          val r = AttendanceRecord(
            date = dateIso,
            staffName = u.name,
            status = "Present",
            checkIn = "09:00",
            checkOut = "17:30",
            remarks = "Auto-marked",
            markedBy = cur.name,
          )
          if (repo.saveAttendance(r).isSuccess) added++
        }
      }
      notifyOk(if (added > 0) "Marked $added staff present" else "All active staff already marked")
      refreshAll()
    }
  }

  fun deleteAttendance(id: String) {
    viewModelScope.launch {
      val res = repo.deleteAttendance(id)
      if (res.isSuccess) { notifyOk("Attendance deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveTransportBill(b: TransportBill) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveTransportBill(b.copy(enteredBy = cur.name))
      if (res.isSuccess) { notifyOk(if (b.id.isBlank()) "Transport bill saved" else "Transport bill updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteTransportBill(id: String) {
    viewModelScope.launch {
      val res = repo.deleteTransportBill(id)
      if (res.isSuccess) { notifyOk("Transport bill deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDamageRepacking(d: DamageRepacking) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDamageRepacking(d.copy(enteredBy = cur.name))
      if (res.isSuccess) { notifyOk(if (d.id.isBlank()) "Damage entry saved" else "Damage entry updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDamageRepacking(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDamageRepacking(id)
      if (res.isSuccess) { notifyOk("Damage entry deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDccApplication(a: DccApplication) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDccApplication(a.copy(enteredBy = cur.name))
      if (res.isSuccess) { notifyOk(if (a.id.isBlank()) "DCC application saved" else "DCC application updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun approveDccApplication(a: DccApplication) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      val res = repo.approveDccApplication(a, cur.name)
      if (res.isSuccess) { notifyOk("DCC application approved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDccApplication(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDccApplication(id)
      if (res.isSuccess) { notifyOk("DCC application deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDoctorHonorarium(h: DoctorHonorarium) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDoctorHonorarium(h.copy(enteredBy = cur.name))
      if (res.isSuccess) { notifyOk(if (h.id.isBlank()) "Honorarium saved" else "Honorarium updated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun markHonorariumPaid(id: String) {
    val cur = _uiState.value.currentUser ?: return
    viewModelScope.launch {
      val res = repo.markHonorariumPaid(id, cur.name)
      if (res.isSuccess) { notifyOk("Marked as Paid"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDoctorHonorarium(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDoctorHonorarium(id)
      if (res.isSuccess) { notifyOk("Honorarium deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- UPGRADED MODULE 1: ATTENDANCE & PAYROLL ACTIONS ----

  fun saveAttDayRecord(rec: AttDayRecord) {
    val cur = _uiState.value.currentUser ?: return
    val stamped = rec.copy(submittedBy = rec.submittedBy.ifBlank { cur.name })
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveAttRecord(stamped)
      if (res.isSuccess) { notifyOk("Attendance saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttBulkDay(date: String, records: List<AttDayRecord>) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveAttBulkDay(date, records)
      if (res.isSuccess) { notifyOk("Bulk attendance saved (${records.size})"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttMonthlyGrid(records: List<AttDayRecord>) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      var ok = 0
      records.forEach { if (repo.saveAttRecord(it).isSuccess) ok++ }
      notifyOk("Saved $ok day cell(s)")
      refreshAll()
    }
  }

  fun approveAttDayRecord(date: String, uid: String, approve: Boolean) {
    viewModelScope.launch {
      val res = repo.approveAttRecord(date, uid, approve)
      if (res.isSuccess) { notifyOk(if (approve) "Attendance approved" else "Attendance rejected"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteAttDayRecord(date: String, uid: String) {
    viewModelScope.launch {
      val res = repo.deleteAttRecord(date, uid)
      if (res.isSuccess) { notifyOk("Record deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttStaff(staff: AttStaffUser, imageDataUrl: String? = null) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveAttStaff(staff, imageDataUrl)
      if (res.isSuccess) { notifyOk("Staff profile saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleAttStaffActive(staff: AttStaffUser) {
    viewModelScope.launch {
      val res = repo.toggleAttStaffActive(staff)
      if (res.isSuccess) { notifyOk(if (staff.active) "${staff.name} deactivated" else "${staff.name} activated"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteAttStaff(uid: String) {
    viewModelScope.launch {
      val res = repo.deleteAttStaff(uid)
      if (res.isSuccess) { notifyOk("Staff deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun importAttStaffFromDepot() {
    val st = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.importAttStaffFromDepotUsers(st.users, st.attStaff, st.activeDepot.name)
      if (res.isSuccess) { notifyOk("Imported ${res.getOrDefault(0)} staff"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttHoliday(date: String, name: String) {
    viewModelScope.launch {
      val res = repo.saveAttHoliday(date, name)
      if (res.isSuccess) { notifyOk("Holiday saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteAttHoliday(date: String) {
    viewModelScope.launch {
      val res = repo.deleteAttHoliday(date)
      if (res.isSuccess) { notifyOk("Holiday removed"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttConfig(cfg: AttConfig) {
    viewModelScope.launch {
      val res = repo.saveAttConfig(cfg)
      if (res.isSuccess) { notifyOk("Attendance time settings saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveAttSignature(key: String, dataUrl: String) {
    viewModelScope.launch {
      val res = repo.saveAttSignature(key, dataUrl)
      if (res.isSuccess) { notifyOk(if (dataUrl.isBlank()) "Signature cleared" else "Signature saved"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- UPGRADED MODULE 2: DAMAGE & REPACKING ACTIONS ----

  fun saveDmgChallan(challan: DmgChallan, nextCounter: Int) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDmgChallan(challan, nextCounter)
      if (res.isSuccess) { notifyOk("Challan ${challan.ref} saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDmgChallan(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDmgChallan(id)
      if (res.isSuccess) { notifyOk("Challan deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDmgProduct(p: DmgProduct) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDmgProduct(p)
      if (res.isSuccess) { notifyOk("Product saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun importDmgProductsCsv(csvText: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.importDmgProductsCsv(csvText)
      if (res.isSuccess) { notifyOk("Imported ${res.getOrDefault(0)} products"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDmgProduct(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDmgProduct(id)
      if (res.isSuccess) { notifyOk("Product deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDmgReason(name: String, type: String) {
    viewModelScope.launch {
      val res = repo.saveDmgReason(name, type)
      if (res.isSuccess) { notifyOk("Reason added"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDmgReason(id: String) {
    viewModelScope.launch {
      val res = repo.deleteDmgReason(id)
      if (res.isSuccess) { notifyOk("Reason deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDmgSignature(key: String, dataUrl: String) {
    viewModelScope.launch {
      val res = repo.saveDmgSignature(key, dataUrl)
      if (res.isSuccess) { notifyOk(if (dataUrl.isBlank()) "Signature cleared" else "Signature saved"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- UPGRADED MODULE 3: DCC APPLICATION ACTIONS ----

  fun saveDccForm(form: DccForm) {
    val cur = _uiState.value.currentUser ?: return
    val stamped = form.copy(createdBy = form.createdBy.ifBlank { cur.name })
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveDccForm(stamped)
      if (res.isSuccess) { notifyOk("DCC Form ${stamped.formNumber} saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun transitionDccForm(key: String, nextStatus: String, remarks: String) {
    viewModelScope.launch {
      val res = repo.transitionDccForm(key, nextStatus, remarks)
      if (res.isSuccess) { notifyOk("Status updated: $nextStatus"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDccForm(key: String) {
    viewModelScope.launch {
      val res = repo.deleteDccForm(key)
      if (res.isSuccess) { notifyOk("DCC Form deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDccApplicant(a: DccApplicant) {
    viewModelScope.launch {
      val res = repo.saveDccApplicant(a)
      if (res.isSuccess) { notifyOk("Applicant saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDccMgmtPerson(node: String, p: DccMgmtPerson) {
    viewModelScope.launch {
      val res = repo.saveDccMgmtPerson(node, p)
      if (res.isSuccess) { notifyOk("Management profile saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveDccUserAccount(u: DccUserAccount) {
    viewModelScope.launch {
      val res = repo.saveDccUserAccount(u)
      if (res.isSuccess) { notifyOk("DCC user saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteDccMasterItem(path: String) {
    viewModelScope.launch {
      val res = repo.deleteDccMasterItem(path)
      if (res.isSuccess) { notifyOk("Entry deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  // ---- UPGRADED MODULE 4: DOCTOR HONORARIUM ACTIONS ----

  fun saveHonPayOrder(po: HonPayOrder) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveHonPayOrder(po)
      if (res.isSuccess) { notifyOk("Pay Order saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun quickSaveHonPoNo(id: String, poNo: String) {
    viewModelScope.launch {
      val res = repo.quickSaveHonPoNo(id, poNo)
      if (res.isSuccess) { notifyOk("PO Number updated"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleCancelHonPo(id: String, isCancelled: Boolean) {
    viewModelScope.launch {
      val res = repo.toggleCancelHonPo(id, isCancelled)
      if (res.isSuccess) { notifyOk(if (isCancelled) "PO Cancelled" else "PO Restored"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteHonPayOrder(id: String) {
    viewModelScope.launch {
      val res = repo.deleteHonPayOrder(id)
      if (res.isSuccess) { notifyOk("Pay Order deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonMpoSale(ym: String, entry: HonSalesEntry) {
    viewModelScope.launch {
      val res = repo.saveHonMpoSale(ym, entry)
      if (res.isSuccess) { notifyOk("MPO sales saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonSalesAlloc(ym: String, mpoId: String, docId: String, alloc: HonSalesAlloc) {
    viewModelScope.launch {
      val res = repo.saveHonSalesAlloc(ym, mpoId, docId, alloc)
      if (res.isSuccess) { notifyOk("Allocation saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun autoDistributeHonMonth(ym: String) {
    val st = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val salesMap = st.honMpoSalesByMonth[ym].orEmpty()
      val res = repo.autoDistributeHonMonth(ym, st.honDoctors, st.honMpos, salesMap, st.honSettings.qualifiedCurrentMonth)
      if (res.isSuccess) { notifyOk("Auto-distributed to ${res.getOrDefault(0)} doctor(s)"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun toggleHonHold(ym: String, docId: String, hold: Boolean) {
    viewModelScope.launch {
      val res = repo.toggleHonHold(ym, docId, hold)
      if (res.isSuccess) { notifyOk(if (hold) "Put on Hold" else "Hold released"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonDoctor(doc: HonDoctor, prevAssignedMpoId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveHonDoctor(doc, prevAssignedMpoId)
      if (res.isSuccess) { notifyOk("Doctor saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteHonDoctor(id: String) {
    viewModelScope.launch {
      val res = repo.deleteHonDoctor(id)
      if (res.isSuccess) { notifyOk("Doctor deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonMpo(mpo: HonMpo) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val res = repo.saveHonMpo(mpo)
      if (res.isSuccess) { notifyOk("MPO saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun deleteHonMpo(id: String) {
    viewModelScope.launch {
      val res = repo.deleteHonMpo(id)
      if (res.isSuccess) { notifyOk("MPO deleted"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonSettings(settings: HonSettings) {
    viewModelScope.launch {
      val res = repo.saveHonSettings(settings)
      if (res.isSuccess) { notifyOk("Honorarium settings saved"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonSignature(key: String, dataUrl: String) {
    viewModelScope.launch {
      val res = repo.saveHonSignature(key, dataUrl)
      if (res.isSuccess) { notifyOk(if (dataUrl.isBlank()) "Signature cleared" else "Signature saved"); refreshAll() }
      else notifyErr(res.exceptionOrNull())
    }
  }

  fun saveHonAreas(areas: List<String>) {
    viewModelScope.launch {
      val res = repo.saveHonAreas(areas)
      if (res.isSuccess) { notifyOk("Areas updated"); refreshAll() } else notifyErr(res.exceptionOrNull())
    }
  }

  override fun onCleared() {
    syncLoopJob?.cancel()
    super.onCleared()
  }
}
