package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppSuite
import com.example.model.AppTab
import com.example.model.AppUser
import com.example.model.CompanyConfig
import com.example.model.DepotConfig
import com.example.model.UserRole
import com.example.util.ImageCodec
import com.example.ui.components.RolePill
import com.example.ui.components.SyncBadge
import com.example.ui.components.UserAvatar
import com.example.ui.screens.AccuDeskDashboardScreen
import com.example.ui.screens.AttendanceModuleScreen
import com.example.ui.screens.BankDashboardScreen
import com.example.ui.screens.BankDepositEntryScreen
import com.example.ui.screens.BankManageScreen
import com.example.ui.screens.BillSummaryScreen
import com.example.ui.screens.ChangePasswordDialog
import com.example.ui.screens.ConvEntryScreen
import com.example.ui.screens.ConvIouScreen
import com.example.ui.screens.ConvLocationsScreen
import com.example.ui.screens.ConvSummaryScreen
import com.example.ui.screens.DamageModuleScreen
import com.example.ui.screens.DccModuleScreen
import com.example.ui.screens.DeliveryBillEntryScreen
import com.example.ui.screens.DeliveryDashboardScreen
import com.example.ui.screens.DeliveryHistoryScreen
import com.example.ui.screens.DepotBillsScreen
import com.example.ui.screens.DepotOverviewScreen
import com.example.ui.screens.DepotParticularsScreen
import com.example.ui.screens.DepotSettingsScreen
import com.example.ui.screens.EditProfileDialog
import com.example.ui.screens.HonorariumModuleScreen
import com.example.ui.screens.IouManagementScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OfficeCleaningScreen
import com.example.ui.screens.OfficeDashboardScreen
import com.example.ui.screens.OfficeDinnerScreen
import com.example.ui.screens.OfficeHsabScreen
import com.example.ui.screens.OfficeLunchScreen
import com.example.ui.screens.SettingsBackupScreen
import com.example.ui.screens.TopSheetScreen
import com.example.ui.screens.TransportBillsScreen
import com.example.ui.screens.UsersManagementScreen
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TealAccent
import com.example.viewmodel.AppUiState
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        val vm: MainViewModel = viewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        MonicoAppRoot(state = state, vm = vm)
      }
    }
  }
}

private fun allowedTabs(role: UserRole, suite: AppSuite): List<AppTab> = when (suite) {
  AppSuite.DASHBOARD -> listOf(AppTab.ACCU_DASHBOARD)
  AppSuite.ATTENDANCE -> listOf(AppTab.ATTENDANCE_MAIN)
  AppSuite.TRANSPORT -> listOf(AppTab.TRANSPORT_MAIN)
  AppSuite.DAMAGE -> listOf(AppTab.DAMAGE_MAIN)
  AppSuite.DCC -> listOf(AppTab.DCC_MAIN)
  AppSuite.HONORARIUM -> listOf(AppTab.HONORARIUM_MAIN)
  AppSuite.DELIVERY -> when (role) {
    UserRole.USER -> listOf(
      AppTab.DELIVERY_DASHBOARD,
      AppTab.DELIVERY_ENTRY,
      AppTab.DELIVERY_HISTORY,
    )
    UserRole.ADMIN -> listOf(
      AppTab.DELIVERY_DASHBOARD,
      AppTab.DELIVERY_ENTRY,
      AppTab.DELIVERY_HISTORY,
      AppTab.DELIVERY_APPROVED,
      AppTab.DELIVERY_IOU,
      AppTab.DELIVERY_SUMMARY,
      AppTab.DELIVERY_TOPSHEET,
      AppTab.USERS,
    )
    UserRole.SUPERADMIN -> listOf(
      AppTab.DELIVERY_DASHBOARD,
      AppTab.DELIVERY_HISTORY,
      AppTab.DELIVERY_APPROVED,
      AppTab.DELIVERY_SUMMARY,
      AppTab.DELIVERY_TOPSHEET,
    )
    UserRole.POWERADMIN, UserRole.SYSTEMADMIN -> listOf(
      AppTab.DELIVERY_DASHBOARD,
      AppTab.DELIVERY_ENTRY,
      AppTab.DELIVERY_HISTORY,
      AppTab.DELIVERY_APPROVED,
      AppTab.DELIVERY_IOU,
      AppTab.DELIVERY_SUMMARY,
      AppTab.DELIVERY_TOPSHEET,
      AppTab.USERS,
    )
  }
  AppSuite.OFFICE -> listOf(
    AppTab.OFFICE_DASHBOARD,
    AppTab.OFFICE_LUNCH,
    AppTab.OFFICE_CLEANING,
    AppTab.OFFICE_DINNER,
    AppTab.OFFICE_HSAB,
  )
  AppSuite.CONVEYANCE -> listOf(
    AppTab.CONV_ENTRY,
    AppTab.CONV_SUMMARY,
    AppTab.CONV_IOU,
    AppTab.CONV_LOCATIONS,
  )
  AppSuite.BANK -> listOf(
    AppTab.BANK_DASHBOARD,
    AppTab.BANK_ENTRY,
    AppTab.BANK_MANAGE,
  )
  AppSuite.DEPOT -> listOf(
    AppTab.DEPOT_OVERVIEW,
    AppTab.DEPOT_BILLS,
    AppTab.DEPOT_PARTICULARS,
  )
  AppSuite.SETTING -> listOf(
    AppTab.DEPOT_SETTINGS,
    AppTab.SETTINGS,
  )
}

private fun suiteIcon(suite: AppSuite): ImageVector = when (suite) {
  AppSuite.DASHBOARD -> Icons.Rounded.Dashboard
  AppSuite.ATTENDANCE -> Icons.Rounded.EventAvailable
  AppSuite.DELIVERY -> Icons.Rounded.LocalShipping
  AppSuite.OFFICE -> Icons.Rounded.Restaurant
  AppSuite.CONVEYANCE -> Icons.Rounded.DirectionsBus
  AppSuite.BANK -> Icons.Rounded.AccountBalance
  AppSuite.DEPOT -> Icons.Rounded.Store
  AppSuite.TRANSPORT -> Icons.Rounded.DirectionsBus
  AppSuite.DAMAGE -> Icons.Rounded.Inventory2
  AppSuite.DCC -> Icons.AutoMirrored.Rounded.Assignment
  AppSuite.HONORARIUM -> Icons.Rounded.MedicalServices
  AppSuite.SETTING -> Icons.Rounded.Settings
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
  AppTab.ACCU_DASHBOARD -> Icons.Rounded.Dashboard
  AppTab.ATTENDANCE_MAIN -> Icons.Rounded.EventAvailable
  AppTab.TRANSPORT_MAIN -> Icons.Rounded.DirectionsBus
  AppTab.DAMAGE_MAIN -> Icons.Rounded.Inventory2
  AppTab.DCC_MAIN -> Icons.AutoMirrored.Rounded.Assignment
  AppTab.HONORARIUM_MAIN -> Icons.Rounded.MedicalServices

  AppTab.DELIVERY_DASHBOARD -> Icons.Rounded.Home
  AppTab.DELIVERY_ENTRY -> Icons.Rounded.AddCircle
  AppTab.DELIVERY_HISTORY -> Icons.Rounded.ReceiptLong
  AppTab.DELIVERY_APPROVED -> Icons.Rounded.Verified
  AppTab.DELIVERY_IOU -> Icons.Rounded.AccountBalanceWallet
  AppTab.DELIVERY_SUMMARY -> Icons.Rounded.BarChart
  AppTab.DELIVERY_TOPSHEET -> Icons.AutoMirrored.Rounded.Assignment
  AppTab.USERS -> Icons.Rounded.People

  AppTab.OFFICE_DASHBOARD -> Icons.Rounded.Dashboard
  AppTab.OFFICE_LUNCH -> Icons.Rounded.Restaurant
  AppTab.OFFICE_CLEANING -> Icons.Rounded.CleaningServices
  AppTab.OFFICE_DINNER -> Icons.Rounded.DinnerDining
  AppTab.OFFICE_HSAB -> Icons.Rounded.EventAvailable

  AppTab.CONV_ENTRY -> Icons.Rounded.DirectionsBus
  AppTab.CONV_SUMMARY -> Icons.Rounded.BarChart
  AppTab.CONV_IOU -> Icons.Rounded.AccountBalanceWallet
  AppTab.CONV_LOCATIONS -> Icons.Rounded.LocationOn

  AppTab.BANK_DASHBOARD -> Icons.Rounded.Dashboard
  AppTab.BANK_ENTRY -> Icons.Rounded.Payments
  AppTab.BANK_MANAGE -> Icons.Rounded.AccountBalance

  AppTab.DEPOT_OVERVIEW -> Icons.Rounded.Dashboard
  AppTab.DEPOT_BILLS -> Icons.Rounded.Store
  AppTab.DEPOT_PARTICULARS -> Icons.Rounded.Category

  AppTab.DEPOT_SETTINGS -> Icons.Rounded.AdminPanelSettings
  AppTab.SETTINGS -> Icons.Rounded.Backup
}

@Composable
private fun MonicoAppRoot(state: AppUiState, vm: MainViewModel) {
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.message, state.errorMessage) {
    val msg = state.errorMessage ?: state.message
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      vm.clearMessage()
    }
  }

  if (state.isCheckingSession) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(NavyDeep),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color.White,
          shadowElevation = 8.dp,
          modifier = Modifier.size(72.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.accudesk_icon),
            contentDescription = "AccuDesk logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        CircularProgressIndicator(color = TealAccent)
        Text("AccuDesk", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Text("Smart Business. Simple Accounting.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
      }
    }
    return
  }

  val user = state.currentUser
  if (user == null) {
    LoginScreen(
      state = state,
      onLookupUserId = vm::lookupUserId,
      onSignInUser = vm::signInLookedUpUser,
      onRetrySync = vm::refreshAll,
    )
    return
  }

  AuthenticatedShell(state = state, user = user, snackbarHostState = snackbarHostState, vm = vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
  state: AppUiState,
  user: AppUser,
  snackbarHostState: SnackbarHostState,
  vm: MainViewModel,
) {
  val canUseAllSuites = user.role != UserRole.USER
  val effectiveSuite = if (canUseAllSuites) state.activeSuite else AppSuite.DELIVERY
  val tabs = remember(user.role, effectiveSuite) { allowedTabs(user.role, effectiveSuite) }
  val activeTab = if (state.activeTab in tabs) state.activeTab else tabs.first()
  val homeTab = tabs.first()

  var showMoreSheet by remember { mutableStateOf(false) }
  var showEditProfile by remember { mutableStateOf(false) }
  var showChangePassword by remember { mutableStateOf(false) }

  BackHandler(enabled = activeTab != homeTab) {
    vm.selectTab(homeTab)
  }
  BackHandler(enabled = canUseAllSuites && effectiveSuite != AppSuite.DASHBOARD && activeTab == homeTab) {
    vm.switchSuite(AppSuite.DASHBOARD)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        SnackbarHost(snackbarHostState) { data ->
          Snackbar(
            snackbarData = data,
            containerColor = if (data.visuals.message.startsWith("Error") || data.visuals.message.contains("failed", ignoreCase = true)) CrimsonErr else NavyDeep,
            contentColor = Color.White,
          )
        }
      },
      topBar = {
        AppHeaderBar(
          user = user,
          activeCompany = state.activeCompany,
          depots = state.depots,
          activeDepot = state.activeDepot,
          activeSuite = effectiveSuite,
          canSwitchSuite = canUseAllSuites,
          syncState = state.syncState,
          onSuiteSwitch = vm::switchSuite,
          onDepotSwitch = vm::selectActiveDepot,
          onRefresh = vm::refreshAll,
          onEditProfile = { showEditProfile = true },
          onChangePassword = { showChangePassword = true },
          onLogout = vm::logout,
        )
      },
      bottomBar = {
        if (!isExpanded && tabs.size > 1) {
          val maxDirect = if (tabs.size <= 5) tabs.size else 4
          val primaryTabs = tabs.take(maxDirect)
          val overflowTabs = if (tabs.size > 5) tabs.drop(4) else emptyList()
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            primaryTabs.forEach { tab ->
              NavigationBarItem(
                selected = activeTab == tab,
                onClick = { vm.selectTab(tab) },
                icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
            if (overflowTabs.isNotEmpty()) {
              NavigationBarItem(
                selected = activeTab in overflowTabs,
                onClick = { showMoreSheet = true },
                icon = { Icon(Icons.Rounded.MoreHoriz, contentDescription = "More menus") },
                label = { Text("More", maxLines = 1) },
                modifier = Modifier.testTag("nav_more"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isExpanded && tabs.size > 1) {
          NavigationRail(
            modifier = Modifier
              .fillMaxHeight()
              .verticalScroll(rememberScrollState()),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            tabs.forEach { tab ->
              NavigationRailItem(
                selected = activeTab == tab,
                onClick = { vm.selectTab(tab) },
                icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
          HorizontalDivider(modifier = Modifier.width(1.dp).fillMaxHeight())
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 1040.dp),
          ) {
            when (activeTab) {
              AppTab.ACCU_DASHBOARD -> AccuDeskDashboardScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onSelectSuite = vm::switchSuite,
                onNavigateTab = { s, t -> vm.switchSuite(s); vm.selectTab(t) },
              )
              AppTab.ATTENDANCE_MAIN -> AttendanceModuleScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onSaveDayRecord = vm::saveAttDayRecord,
                onSaveBulkDay = vm::saveAttBulkDay,
                onSaveMonthlyGrid = vm::saveAttMonthlyGrid,
                onApproveRecord = vm::approveAttDayRecord,
                onDeleteRecord = vm::deleteAttDayRecord,
                onSaveStaff = vm::saveAttStaff,
                onToggleStaffActive = vm::toggleAttStaffActive,
                onDeleteStaff = vm::deleteAttStaff,
                onImportDepotStaff = vm::importAttStaffFromDepot,
                onSaveHoliday = vm::saveAttHoliday,
                onDeleteHoliday = vm::deleteAttHoliday,
                onSaveConfig = vm::saveAttConfig,
                onSaveSignature = vm::saveAttSignature,
              )
              AppTab.TRANSPORT_MAIN -> TransportBillsScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onSave = vm::saveTransportBill,
                onDelete = vm::deleteTransportBill,
              )
              AppTab.DAMAGE_MAIN -> DamageModuleScreen(
                state = state,
                onSaveChallan = vm::saveDmgChallan,
                onDeleteChallan = vm::deleteDmgChallan,
                onSaveProduct = vm::saveDmgProduct,
                onImportCsv = vm::importDmgProductsCsv,
                onDeleteProduct = vm::deleteDmgProduct,
                onSaveReason = vm::saveDmgReason,
                onDeleteReason = vm::deleteDmgReason,
                onSaveSignature = vm::saveDmgSignature,
              )
              AppTab.DCC_MAIN -> DccModuleScreen(
                state = state,
                onSaveForm = vm::saveDccForm,
                onTransitionForm = vm::transitionDccForm,
                onDeleteForm = vm::deleteDccForm,
                onSaveApplicant = vm::saveDccApplicant,
                onSaveMgmt = vm::saveDccMgmtPerson,
                onSaveDccUser = vm::saveDccUserAccount,
                onDeleteMaster = vm::deleteDccMasterItem,
              )
              AppTab.HONORARIUM_MAIN -> HonorariumModuleScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onSavePayOrder = vm::saveHonPayOrder,
                onQuickSavePoNo = vm::quickSaveHonPoNo,
                onToggleCancelPo = vm::toggleCancelHonPo,
                onDeletePayOrder = vm::deleteHonPayOrder,
                onSaveMpoSale = vm::saveHonMpoSale,
                onSaveSalesAlloc = vm::saveHonSalesAlloc,
                onAutoDistribute = vm::autoDistributeHonMonth,
                onToggleHold = vm::toggleHonHold,
                onSaveDoctor = vm::saveHonDoctor,
                onDeleteDoctor = vm::deleteHonDoctor,
                onSaveMpo = vm::saveHonMpo,
                onDeleteMpo = vm::deleteHonMpo,
                onSaveSettings = vm::saveHonSettings,
                onSaveSignature = vm::saveHonSignature,
                onSaveAreas = vm::saveHonAreas,
              )
              AppTab.DELIVERY_DASHBOARD -> DeliveryDashboardScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onStartBillFromIou = vm::startBillFromIou,
              )
              AppTab.DELIVERY_ENTRY -> DeliveryBillEntryScreen(
                state = state,
                onSubmit = vm::submitDeliveryBill,
                onCancelEdit = {
                  val wasApproved = state.editingBill?.status == "green"
                  vm.cancelBillEdit()
                  vm.selectTab(if (wasApproved) AppTab.DELIVERY_APPROVED else AppTab.DELIVERY_HISTORY)
                },
              )
              AppTab.DELIVERY_HISTORY -> DeliveryHistoryScreen(
                state = state,
                approvedMode = false,
                onMonthChange = vm::setGlobalMonth,
                onEditBill = vm::startEditBill,
                onDeleteBill = vm::deleteDeliveryBill,
                onSaveDeduction = vm::saveDeduction,
                onApproveBill = vm::approveBill,
              )
              AppTab.DELIVERY_APPROVED -> DeliveryHistoryScreen(
                state = state,
                approvedMode = true,
                onMonthChange = vm::setGlobalMonth,
                onEditBill = vm::startEditBill,
                onDeleteBill = vm::deleteDeliveryBill,
                onSaveDeduction = vm::saveDeduction,
                onApproveBill = vm::approveBill,
              )
              AppTab.DELIVERY_IOU -> IouManagementScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onSaveIou = vm::saveIou,
                onSettleBillPayment = vm::settleBillPayment,
                onEditIou = vm::startEditIou,
                onCancelEdit = vm::cancelEditIou,
                onDeleteIou = vm::deleteIou,
              )
              AppTab.DELIVERY_SUMMARY -> BillSummaryScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
              )
              AppTab.DELIVERY_TOPSHEET -> TopSheetScreen(
                state = state,
                onMonthChange = vm::setGlobalMonth,
                onGenerateReport = vm::generateTopSheet,
              )
              AppTab.USERS -> UsersManagementScreen(
                state = state,
                onSaveUser = vm::saveUser,
                onToggleActive = vm::toggleUserActive,
                onDeleteUser = vm::deleteUser,
              )
              AppTab.DEPOT_SETTINGS -> DepotSettingsScreen(
                state = state,
                onSelectCompanyFilter = vm::setSelectedCompanyFilter,
                onSaveCompany = vm::saveCompany,
                onDeleteCompany = vm::deleteCompany,
                onSelectActiveDepot = vm::selectActiveDepot,
                onSaveDepot = vm::saveDepot,
                onDeleteDepot = vm::deleteDepot,
                onTestConnection = vm::testDepotConnection,
                onClearTestResult = vm::clearDepotTestResult,
                onFilterDepotChanged = vm::setDepotUserFilter,
                onSaveDepotUser = vm::saveUserForDepot,
                onToggleUserActive = vm::toggleUserActiveForDepot,
                onDeleteUser = vm::deleteUserForDepot,
              )
              AppTab.SETTINGS -> SettingsBackupScreen(
                state = state,
                onExportBackup = vm::exportBackup,
                onRestoreBackup = vm::restoreBackup,
                onPreviewDelete = vm::previewDeleteMonth,
                onDeleteMonth = vm::deleteMonthData,
              )

              AppTab.OFFICE_DASHBOARD -> OfficeDashboardScreen(
                state = state,
                onNavigate = vm::selectTab,
              )
              AppTab.OFFICE_LUNCH -> OfficeLunchScreen(
                state = state,
                onLoadHolidays = vm::loadHolidaysForYear,
                onSave = vm::saveLunchBill,
                onDelete = vm::deleteLunchBill,
              )
              AppTab.OFFICE_CLEANING -> OfficeCleaningScreen(
                state = state,
                onSave = vm::saveCleaningBill,
                onDelete = vm::deleteCleaningBill,
              )
              AppTab.OFFICE_DINNER -> OfficeDinnerScreen(
                state = state,
                onSave = vm::saveDinnerBill,
                onStartEdit = vm::startEditDinner,
                onCancelEdit = vm::cancelEditDinner,
                onDelete = vm::deleteDinnerBill,
              )
              AppTab.OFFICE_HSAB -> OfficeHsabScreen(
                state = state,
                onLoadHolidays = vm::loadHolidaysForYear,
                onSave = vm::saveHsabBill,
                onStartEdit = vm::startEditHsab,
                onCancelEdit = vm::cancelEditHsab,
                onDelete = vm::deleteHsabBill,
              )

              AppTab.CONV_ENTRY -> ConvEntryScreen(
                state = state,
                onSaveBill = vm::saveConvBill,
                onDeleteBill = vm::deleteConvBill,
              )
              AppTab.CONV_SUMMARY -> ConvSummaryScreen(state = state)
              AppTab.CONV_IOU -> ConvIouScreen(
                state = state,
                onSaveIou = vm::saveConvIou,
                onDeleteIou = vm::deleteConvIou,
              )
              AppTab.CONV_LOCATIONS -> ConvLocationsScreen(
                state = state,
                onSaveLocation = vm::saveConvLocation,
                onDeleteLocation = vm::deleteConvLocation,
              )

              AppTab.BANK_DASHBOARD -> BankDashboardScreen(
                state = state,
                onDeleteDeposit = vm::deleteBankDeposit,
              )
              AppTab.BANK_ENTRY -> BankDepositEntryScreen(
                state = state,
                onSaveDeposit = vm::saveBankDeposit,
              )
              AppTab.BANK_MANAGE -> BankManageScreen(
                state = state,
                onSaveBank = vm::saveBank,
                onToggleActive = vm::toggleBankActive,
                onDeleteBank = vm::deleteBank,
              )

              AppTab.DEPOT_OVERVIEW -> DepotOverviewScreen(state = state)
              AppTab.DEPOT_BILLS -> DepotBillsScreen(
                state = state,
                onSaveBill = vm::saveDepotBill,
                onToggleCheck = vm::toggleDepotBillCheck,
                onDeleteBill = vm::deleteDepotBill,
              )
              AppTab.DEPOT_PARTICULARS -> DepotParticularsScreen(
                state = state,
                onSaveParticular = vm::saveDepotParticular,
                onDeleteParticular = vm::deleteDepotParticular,
              )
            }
          }
        }
      }
    }

    if (showMoreSheet && tabs.size > 5) {
      val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ModalBottomSheet(
        onDismissRequest = { showMoreSheet = false },
        sheetState = sheetState,
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
          Text(
            "More Modules",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
          )
          tabs.drop(4).forEach { tab ->
            ListItem(
              headlineContent = { Text(tab.label, fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Normal) },
              leadingContent = {
                Icon(
                  tabIcon(tab),
                  contentDescription = null,
                  tint = if (activeTab == tab) TealAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              },
              modifier = Modifier
                .clickable {
                  showMoreSheet = false
                  vm.selectTab(tab)
                }
                .testTag("sheet_${tab.name.lowercase()}"),
            )
          }
        }
      }
    }
  }

  if (showEditProfile) {
    EditProfileDialog(
      user = user,
      onDismiss = { showEditProfile = false },
      onSave = vm::updateMyProfile,
    )
  }

  if (showChangePassword) {
    ChangePasswordDialog(
      onDismiss = { showChangePassword = false },
      onChange = vm::changeMyPassword,
    )
  }
}

@Composable
private fun AppHeaderBar(
  user: AppUser,
  activeCompany: CompanyConfig,
  depots: List<DepotConfig>,
  activeDepot: DepotConfig,
  activeSuite: AppSuite,
  canSwitchSuite: Boolean,
  syncState: com.example.model.SyncState,
  onSuiteSwitch: (AppSuite) -> Unit,
  onDepotSwitch: (DepotConfig) -> Unit,
  onRefresh: () -> Unit,
  onEditProfile: () -> Unit,
  onChangePassword: () -> Unit,
  onLogout: () -> Unit,
) {
  var profileMenuOpen by remember { mutableStateOf(false) }
  var depotMenuOpen by remember { mutableStateOf(false) }
  // Strict isolation: only System Admin and Power Admin can switch depots (DIC is locked to assigned depot)
  val canSwitchDepot = user.role == UserRole.SYSTEMADMIN || user.role == UserRole.POWERADMIN
  val switchableDepots = remember(depots, user) {
    when (user.role) {
      UserRole.SYSTEMADMIN -> depots.filter { it.isActive }
      UserRole.POWERADMIN -> depots.filter { it.isActive && it.companyId.equals(user.companyId, ignoreCase = true) }
      else -> emptyList()
    }
  }
  val compLogoBitmap = remember(activeCompany.logo) { ImageCodec.decodeDataUrl(activeCompany.logo) }

  Surface(
    color = NavyDeep,
    shadowElevation = 4.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = canSwitchSuite) { onSuiteSwitch(AppSuite.DASHBOARD) },
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.size(38.dp),
          ) {
            if (compLogoBitmap != null) {
              Image(
                bitmap = compLogoBitmap,
                contentDescription = activeCompany.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Image(
                painter = painterResource(id = R.drawable.accudesk_icon),
                contentDescription = "AccuDesk",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
          Column {
            Text(
              activeCompany.name.ifBlank { "AccuDesk" },
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              "${activeDepot.name} Depot • ${user.role.shortLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.72f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (canSwitchDepot && switchableDepots.isNotEmpty()) {
            Box {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { depotMenuOpen = true }
                  .testTag("depot_switcher_btn"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch depot", tint = Color(0xFF5EEAD4), modifier = Modifier.size(16.dp))
                  Text(activeDepot.code.ifBlank { activeDepot.name.take(3) }, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                }
              }
              DropdownMenu(expanded = depotMenuOpen, onDismissRequest = { depotMenuOpen = false }) {
                switchableDepots.forEach { depot ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        "${depot.name} (${depot.code})",
                        fontWeight = if (depot.id == activeDepot.id) FontWeight.Bold else FontWeight.Normal,
                      )
                    },
                    leadingIcon = {
                      Icon(
                        Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = if (depot.id == activeDepot.id) TealAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    onClick = {
                      depotMenuOpen = false
                      if (depot.id != activeDepot.id) onDepotSwitch(depot)
                    },
                  )
                }
              }
            }
          }
          SyncBadge(state = syncState, onClick = onRefresh, modifier = Modifier.testTag("sync_badge"))
          Box {
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable { profileMenuOpen = true }
                .padding(2.dp)
                .testTag("profile_menu_button"),
            ) {
              UserAvatar(name = user.name, photoUrl = user.photoUrl, size = 36.dp)
            }
            DropdownMenu(
              expanded = profileMenuOpen,
              onDismissRequest = { profileMenuOpen = false },
            ) {
              Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${user.userId} • ${user.depot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RolePill(user.role)
              }
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text("Edit Profile") },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = { profileMenuOpen = false; onEditProfile() },
              )
              DropdownMenuItem(
                text = { Text("Change Password") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                onClick = { profileMenuOpen = false; onChangePassword() },
              )
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text("Sign Out", color = CrimsonErr, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = CrimsonErr) },
                onClick = { profileMenuOpen = false; onLogout() },
              )
            }
          }
        }
      }

      if (canSwitchSuite) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AppSuite.entries.forEach { suite ->
            val selected = activeSuite == suite
            Surface(
              shape = RoundedCornerShape(9.dp),
              color = if (selected) TealAccent else Color.Transparent,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .clip(RoundedCornerShape(9.dp))
                .clickable { onSuiteSwitch(suite) }
                .testTag("suite_${suite.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  suiteIcon(suite),
                  contentDescription = null,
                  tint = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  suite.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }
    }
  }
}
