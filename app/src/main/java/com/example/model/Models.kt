package com.example.model

enum class UserRole(val key: String, val label: String, val shortLabel: String) {
  USER("user", "Delivery Assistant", "DA"),
  ADMIN("admin", "Admin (DIC)", "DIC"),
  SUPERADMIN("superadmin", "Super Admin (RSM)", "RSM"),
  POWERADMIN("poweradmin", "Power Admin", "PA"),
  SYSTEMADMIN("systemadmin", "System Admin", "SYS");

  companion object {
    fun fromKey(key: String?): UserRole = entries.firstOrNull { it.key == key?.lowercase() } ?: USER
  }
}

enum class AppSuite(val label: String) {
  DASHBOARD("Dashboard"),
  ATTENDANCE("Attendance"),
  BANK("Bank Deposit"),
  CONVEYANCE("Conveyance Bill"),
  DELIVERY("Delivery & IOU"),
  DCC("DCC Application"),
  DEPOT("Depot Bill"),
  HONORARIUM("Doctor Honorarium"),
  DAMAGE("Damage & Repacking"),
  OFFICE("Lunch Bills"),
  TRANSPORT("Transport Bill"),
  SETTING("Setting"),
}

enum class AppTab(val label: String, val suite: AppSuite) {
  ACCU_DASHBOARD("Dashboard", AppSuite.DASHBOARD),
  ATTENDANCE_MAIN("Attendance", AppSuite.ATTENDANCE),
  TRANSPORT_MAIN("Transport", AppSuite.TRANSPORT),
  DAMAGE_MAIN("Damage", AppSuite.DAMAGE),
  DCC_MAIN("DCC App", AppSuite.DCC),
  HONORARIUM_MAIN("Honorarium", AppSuite.HONORARIUM),

  DELIVERY_DASHBOARD("Home", AppSuite.DELIVERY),
  DELIVERY_ENTRY("Entry", AppSuite.DELIVERY),
  DELIVERY_HISTORY("Bills", AppSuite.DELIVERY),
  DELIVERY_APPROVED("Approved", AppSuite.DELIVERY),
  DELIVERY_IOU("IOU", AppSuite.DELIVERY),
  DELIVERY_SUMMARY("Summary", AppSuite.DELIVERY),
  DELIVERY_TOPSHEET("Top Sheet", AppSuite.DELIVERY),
  USERS("Users", AppSuite.DELIVERY),

  OFFICE_DASHBOARD("Overview", AppSuite.OFFICE),
  OFFICE_LUNCH("Lunch", AppSuite.OFFICE),
  OFFICE_CLEANING("Cleaning", AppSuite.OFFICE),
  OFFICE_DINNER("Dinner", AppSuite.OFFICE),
  OFFICE_HSAB("HSAB", AppSuite.OFFICE),

  CONV_ENTRY("Entry", AppSuite.CONVEYANCE),
  CONV_SUMMARY("Summary", AppSuite.CONVEYANCE),
  CONV_IOU("IOU", AppSuite.CONVEYANCE),
  CONV_LOCATIONS("Locations", AppSuite.CONVEYANCE),

  BANK_DASHBOARD("Overview", AppSuite.BANK),
  BANK_ENTRY("Deposit", AppSuite.BANK),
  BANK_MANAGE("Banks", AppSuite.BANK),

  DEPOT_OVERVIEW("Overview", AppSuite.DEPOT),
  DEPOT_BILLS("Bills", AppSuite.DEPOT),
  DEPOT_PARTICULARS("Particulars", AppSuite.DEPOT),

  DEPOT_SETTINGS("Setting", AppSuite.SETTING),
  SETTINGS("Backup", AppSuite.SETTING),
}

enum class SyncState { CONNECTING, SYNCED, OFFLINE, ERROR }

data class CompanyConfig(
  val id: String,
  val name: String = "",
  val address: String = "",
  val phone: String = "",
  val logo: String = "",
  val powerAdminKey: String = "",
  val powerAdminId: String = "",
  val powerAdminName: String = "",
  val apiKey: String = "",
  val authDomain: String = "",
  val databaseUrl: String = "",
  val projectId: String = "",
  val storageBucket: String = "",
  val messagingSenderId: String = "",
  val appId: String = "",
  val measurementId: String = "",
  val attendanceDbUrl: String = "",
  val damageDbUrl: String = "",
  val dccDbUrl: String = "",
  val honorariumDbUrl: String = "",
  val isDefault: Boolean = false,
  val isActive: Boolean = true,
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
)

data class DepotConfig(
  val id: String,
  val companyId: String = "monico",
  val code: String = "",
  val name: String = "",
  val address: String = "",
  val phone: String = "",
  val apiKey: String = "",
  val authDomain: String = "",
  val databaseUrl: String = "",
  val projectId: String = "",
  val storageBucket: String = "",
  val messagingSenderId: String = "",
  val appId: String = "",
  val measurementId: String = "",
  val attendanceDbUrl: String = "",
  val damageDbUrl: String = "",
  val dccDbUrl: String = "",
  val honorariumDbUrl: String = "",
  val isDefault: Boolean = false,
  val isActive: Boolean = true,
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
) {
  fun dbUrlFor(module: String): String {
    val specific = when (module.lowercase()) {
      "attendance" -> attendanceDbUrl
      "damage" -> damageDbUrl
      "dcc" -> dccDbUrl
      "honorarium" -> honorariumDbUrl
      else -> ""
    }
    return specific.ifBlank { databaseUrl }
  }
}

data class AppUser(
  val key: String,
  val userId: String = "",
  val name: String = "",
  val phone: String = "",
  val companyId: String = "",
  val companyName: String = "",
  val depot: String = "Kushtia",
  val depotId: String = "",
  val username: String = "",
  val email: String = "",
  val role: UserRole = UserRole.USER,
  val photoUrl: String = "",
  val isActive: Boolean = true,
)

data class OnlineUser(
  val key: String,
  val name: String = "",
  val role: String = "user",
  val location: String = "Unknown",
  val ip: String = "Unknown",
  val lastOnline: Long = 0L,
)

data class ExpenseItem(
  val date: String = "",
  val from: String = "",
  val to: String = "",
  val mode: String = "Rickshaw",
  val amount: Double = 0.0,
  val da: Double = 0.0,
  val deduction: Double = 0.0,
) {
  val gross: Double get() = amount + da
  val net: Double get() = (amount + da - deduction).coerceAtLeast(0.0)
}

data class DeliveryBill(
  val id: String,
  val year: String,
  val month: String,
  val daKey: String,
  val daName: String = "",
  val depot: String = "Kushtia",
  val depDate: String = "",
  val retDate: String = "",
  val submitDate: String = "",
  val route: String = "",
  val mpo: String = "",
  val summaryNo: String = "",
  val invoiceVal: Double = 0.0,
  val returnVal: Double = 0.0,
  val soldVal: Double = 0.0,
  val invoiceQty: Int = 0,
  val bundleQty: Int = 0,
  val totalAmount: Double = 0.0,
  val originalAmount: Double = 0.0,
  val deduction: Double = 0.0,
  val status: String = "red", // draft, red (pending), orange (checked), green (approved)
  val iouId: String? = null,
  val iouAmount: Double = 0.0,
  val remarks: String = "",
  val checkedBy: String = "",
  val recheckedBy: String = "",
  val approvedBy: String = "",
  val timestamp: Long = 0L,
  val expenses: List<ExpenseItem> = emptyList(),
) {
  val effectiveDate: String get() = submitDate.ifBlank { depDate }
  val grossBill: Double get() = if (originalAmount > 0) originalAmount else totalAmount + deduction
  val userCostPct: Double get() = if (invoiceVal > 0) (grossBill / invoiceVal) * 100.0 else 0.0
  val payableCostPct: Double get() = if (invoiceVal > 0) (totalAmount / invoiceVal) * 100.0 else 0.0
}

data class IouItem(
  val id: String,
  val year: String,
  val month: String,
  val daKey: String,
  val date: String = "",
  val daId: String = "",
  val daName: String = "",
  val territory: String = "",
  val mpo: String = "",
  val summary: String = "",
  val sales: Double = 0.0,
  val returnVal: Double = 0.0,
  val soldVal: Double = 0.0,
  val qty: Int = 0,
  val bundleQty: Int = 0,
  val taka: Double = 0.0,
  val percent: String = "0",
  val status: String = "active", // active, used
  val type: String = "Delivery",
  val remarks: String = "",
  val suggestPercent: Double = 2.5,
  val extraPayable: Double? = null,
  val linkedBillKey: String? = null,
) {
  val effectiveAmount: Double get() = taka + (extraPayable ?: 0.0)
  val isBillRequired: Boolean get() = type == "Delivery" || type == "Collection" || type == "Return"
  val isNoBill: Boolean get() = type == "General" || type == "Bill Payment"
}

data class TopSheetReport(
  val reportId: String,
  val month: String,
  val monthLabel: String,
  val generatedAt: Long,
  val generatedBy: String,
  val sales: Double,
  val costPercent: Double,
  val details: Map<String, Double>,
  val grandTotal: Double,
)

data class HolidayInfo(
  val date: String, // YYYY-MM-DD
  val name: String,
)

data class LunchBill(
  val id: String,
  val name: String = "",
  val month: String = "",
  val date: String = "",
  val totalDays: Int = 0,
  val friday: Int = 0,
  val govtHoliday: Int = 0,
  val othersHoliday: Int = 0,
  val leave: Int = 0,
  val working: Int = 0,
  val rate: Double = 60.0,
  val amount: Double = 0.0,
  val remarks: String = "",
  val timestamp: Long = 0L,
)

data class CleaningBill(
  val id: String,
  val billNo: String = "",
  val name: String = "",
  val designation: String = "Depot In-charge",
  val month: String = "",
  val date: String = "",
  val amount: Double = 1000.0,
  val remarks: String = "",
  val timestamp: Long = 0L,
)

data class DinnerBill(
  val id: String,
  val name: String = "",
  val date: String = "",
  val location: String = "",
  val purpose: String = "",
  val persons: Double = 0.0,
  val cost: Double = 0.0,
  val total: Double = 0.0,
  val remarks: String = "",
  val timestamp: Long = 0L,
)

data class HsabRow(
  val date: String = "",
  val holidayName: String = "",
  val history: String = "",
  val rate: Double = 350.0,
  val days: Double = 1.0,
) {
  val total: Double get() = rate * days
}

data class HsabBill(
  val id: String,
  val billNo: String = "",
  val name: String = "",
  val designation: String = "DIC",
  val department: String = "Distribution",
  val month: String = "",
  val date: String = "",
  val rows: List<HsabRow> = emptyList(),
  val total: Double = 0.0,
  val timestamp: Long = 0L,
)

data class DeletePreviewRow(
  val node: String,
  val path: String,
  val recordCount: Int,
  val groupCount: Int,
  val samples: List<String>,
  val error: String? = null,
)

// ---- CONVEYANCE BILL MODELS ----

data class ConvRow(
  val from: String = "",
  val to: String = "",
  val mode: String = "Rickshaw",
  val amount: Double = 0.0,
)

data class ConvBill(
  val id: String = "",
  val billNo: String = "",
  val billDate: String = "",
  val name: String = "",
  val depot: String = "Kushtia",
  val dept: String = "Distribution",
  val purpose: String = "",
  val rows: List<ConvRow> = emptyList(),
  val total: Double = 0.0,
  val iouId: String? = null,
  val cnNumber: String = "",
  val convType: String = "",
  val ref: String = "",
  val timestamp: Long = 0L,
)

data class ConvIou(
  val id: String = "",
  val iouNo: String = "",
  val iouDate: String = "",
  val name: String = "",
  val depot: String = "Kushtia",
  val dept: String = "Distribution",
  val purpose: String = "",
  val convType: String = "",
  val cnNumber: String = "",
  val ref: String = "",
  val amount: Double = 0.0,
  val iouType: String = "Bill Entry",
  val status: String = "Pending", // Pending, Used, Auto Used
  val usedInBillId: String? = null,
  val timestamp: Long = 0L,
)

data class ConvLocation(
  val id: String = "",
  val name: String = "",
  val timestamp: Long = 0L,
)

// ---- BANK DEPOSIT MODELS ----

data class BankItem(
  val id: String = "",
  val name: String = "",
  val accountNo: String = "",
  val branch: String = "",
  val isActive: Boolean = true,
)

data class BankDeposit(
  val id: String = "",
  val month: String = "",
  val date: String = "",
  val bankId: String = "",
  val bankName: String = "",
  val accountNo: String = "",
  val branch: String = "",
  val amount: Double = 0.0,
  val territory: String = "",
  val trxNo: String = "",
)

// ---- DEPOT BILL MODELS ----

data class DepotCategory(
  val id: String = "",
  val name: String = "",
  val color: String = "#0D9488",
)

data class DepotParticular(
  val id: String = "",
  val name: String = "",
  val category: String = "",
)

data class DepotBillItem(
  val id: String = "",
  val month: String = "",
  val category: String = "",
  val particular: String = "",
  val qty: Int = 1,
  val ref: String = "",
  val type: String = "Debit", // Debit or Credit
  val amount: Double = 0.0,
  val checked: Boolean = false,
  val checkedByName: String = "",
)

// ---- ACCUDESK OPERATIONS MODULES ----

data class AttendanceRecord(
  val id: String = "",
  val date: String = "",
  val staffName: String = "",
  val status: String = "Present", // Present, Late, Absent, Leave
  val checkIn: String = "09:00",
  val checkOut: String = "17:30",
  val remarks: String = "",
  val markedBy: String = "",
  val timestamp: Long = 0L,
)

data class TransportBill(
  val id: String = "",
  val date: String = "",
  val billNo: String = "",
  val vehicle: String = "",
  val challanNo: String = "",
  val from: String = "",
  val to: String = "",
  val amount: Double = 0.0,
  val labour: Double = 0.0,
  val total: Double = 0.0,
  val status: String = "Pending", // Pending, Approved, Paid
  val remarks: String = "",
  val enteredBy: String = "",
  val timestamp: Long = 0L,
)

data class DamageRepacking(
  val id: String = "",
  val date: String = "",
  val refNo: String = "",
  val productName: String = "",
  val batchNo: String = "",
  val qty: Int = 1,
  val damageValue: Double = 0.0,
  val repackCost: Double = 0.0,
  val status: String = "Reported", // Reported, Repacked, Settled
  val reason: String = "",
  val enteredBy: String = "",
  val timestamp: Long = 0L,
)

data class DccApplication(
  val id: String = "",
  val date: String = "",
  val appNo: String = "",
  val applicant: String = "",
  val partyName: String = "",
  val requestedAmount: Double = 0.0,
  val approvedAmount: Double = 0.0,
  val status: String = "Pending", // Pending, Approved, Rejected
  val subject: String = "",
  val enteredBy: String = "",
  val timestamp: Long = 0L,
)

data class DoctorHonorarium(
  val id: String = "",
  val date: String = "",
  val voucherNo: String = "",
  val doctorName: String = "",
  val specialty: String = "",
  val territory: String = "",
  val purpose: String = "",
  val amount: Double = 0.0,
  val paymentMode: String = "Cash",
  val status: String = "Pending", // Pending, Paid
  val remarks: String = "",
  val enteredBy: String = "",
  val timestamp: Long = 0L,
)

// ---- UPGRADED MODULE 1: ATTENDANCE & PAYROLL ----

data class AttConfig(
  val startTime: String = "08:30",
  val lateTime: String = "09:10",
  val endTime: String = "19:00",
  val checkoutUnlockTime: String = "19:00",
)

data class AttStaffUser(
  val uid: String = "",
  val id: String = "",
  val name: String = "",
  val designation: String = "",
  val department: String = "Distribution",
  val depot: String = "Kushtia",
  val joinDate: String = "",
  val salary: Double = 0.0,
  val mobile: String = "",
  val role: String = "DA", // DIC, ADIC, DA
  val password: String = "",
  val active: Boolean = true,
  val deactivatedAt: String = "",
)

data class AttHoliday(
  val date: String = "",
  val name: String = "",
)

data class AttDayRecord(
  val date: String = "",
  val uid: String = "",
  val status: String = "P", // P, A, T, L, H
  val approved: Boolean = true,
  val submittedBy: String = "",
  val inTime: String = "",
  val outTime: String = "",
  val inLocation: String = "",
  val outLocation: String = "",
  val image: String = "",
)

// ---- UPGRADED MODULE 2: DAMAGE & REPACKING ----

data class DmgProduct(
  val id: String = "",
  val name: String = "",
  val pack: String = "",
  val mrp: Double = 0.0,
)

data class DmgReason(
  val id: String = "",
  val name: String = "",
  val type: String = "repacking", // repacking | damage
)

data class DmgEntry(
  val product: String = "",
  val packSize: String = "",
  val batch: String = "",
  val mfgDate: String = "",
  val expDate: String = "",
  val qty: Int = 1,
  val mrp: Double = 0.0,
  val reason: String = "",
  val remarks: String = "",
)

data class DmgChallan(
  val id: String = "",
  val type: String = "repacking", // repacking | damage
  val ref: String = "",
  val date: String = "",
  val createdAt: String = "",
  val entries: List<DmgEntry> = emptyList(),
)

data class DmgSignatures(
  val dic: String = "",
  val srRsm: String = "",
)

// ---- UPGRADED MODULE 3: DCC APPLICATION ----

data class DccSignatures(
  val mpo: String = "",
  val am: String = "",
  val rsm: String = "",
  val pmd: String = "",
  val hop: String = "",
  val it: String = "",
  val dic: String = "",
)

data class DccForm(
  val key: String = "",
  val formNumber: String = "",
  val formId: String = "",
  val dateBangla: String = "",
  val chemistCode: String = "",
  val pharmacyName: String = "",
  val pharmacyAddress: String = "",
  val dccName: String = "",
  val dccMobile: String = "",
  val startDate: String = "",
  val endDate: String = "",
  val salesAmount: Double = 0.0,
  val discountPercent: Double = 0.0,
  val applicantId: String = "",
  val depotName: String = "Kushtia",
  val region: String = "",
  val territory: String = "",
  val mpoName: String = "",
  val amName: String = "",
  val rsmName: String = "",
  val dicName: String = "",
  val dicDate: String = "",
  val chemistSignText: String = "",
  val signatures: DccSignatures = DccSignatures(),
  val status: String = "Pending at AM",
  val remarks: String = "",
  val createdBy: String = "",
  val createdAt: String = "",
  val updatedAt: String = "",
)

data class DccApplicant(
  val id: String = "",
  val name: String = "",
  val depotName: String = "",
  val region: String = "",
  val territory: String = "",
  val mobile: String = "",
)

data class DccMgmtPerson(
  val id: String = "",
  val name: String = "",
  val region: String = "",
  val phone: String = "",
)

data class DccUserAccount(
  val id: String = "",
  val username: String = "",
  val role: String = "MPO", // MPO, AM, RSM, DIC, Admin
  val name: String = "",
  val password: String = "",
)

// ---- UPGRADED MODULE 4: DOCTOR HONORARIUM ----

data class HonMpoTransfer(
  val date: String = "",
  val prevMpoId: String = "",
  val newMpoId: String = "",
)

data class HonDoctor(
  val id: String = "",
  val doctorId: String = "",
  val name: String = "",
  val degree: String = "",
  val specialty: String = "",
  val chamber: String = "",
  val mobile: String = "",
  val territory: String = "",
  val amount: Double = 0.0,
  val bankName: String = "",
  val acNo: String = "",
  val branchName: String = "",
  val assignedMpoId: String = "",
  val mpoHistory: List<HonMpoTransfer> = emptyList(),
  val active: Boolean = true,
)

data class HonMpo(
  val id: String = "",
  val name: String = "",
  val employeeId: String = "",
  val area: String = "",
  val territory: String = "",
  val mobile: String = "",
  val joiningDate: String = "",
  val active: Boolean = true,
)

data class HonSalesEntry(
  val mpoId: String = "",
  val month: String = "",
  val tp1: Double = 0.0,
  val tp2: Double = 0.0,
  val commit: Double = 0.0,
)

data class HonPayOrder(
  val id: String = "",
  val doctorId: String = "",
  val mpoId: String = "",
  val amount: Double = 0.0,
  val month: String = "",
  val payOrderNo: String = "",
  val poDate: String = "",
  val poType: String = "In Favor of Doctor",
  val commission: Double = 0.0,
  val vat: Double = 0.0,
  val tp1: Double = 0.0,
  val tp2: Double = 0.0,
  val remarks: String = "",
  val poImage: String = "",
  val isCancelled: Boolean = false,
)

data class HonSalesAlloc(
  val amount: Double = 0.0,
  val defaultAmount: Double = 0.0,
  val manuallyEdited: Boolean = false,
)

data class HonSlab(
  val min: Double = 0.0,
  val max: Double = 0.0,
  val commission: Double = 0.0,
)

data class HonSettings(
  val defaultType: String = "In Favor of Doctor",
  val commissionSlabs: List<HonSlab> = listOf(
    HonSlab(1.0, 10000.0, 30.0),
    HonSlab(10001.0, 25000.0, 40.0),
    HonSlab(25001.0, 100000.0, 60.0),
    HonSlab(100001.0, 500000.0, 120.0),
  ),
  val qualifiedCurrentMonth: Double = 80000.0,
  val qualifiedNextMonth: Double = 80000.0,
  val dicSign: String = "",
  val rsmSign: String = "",
)


