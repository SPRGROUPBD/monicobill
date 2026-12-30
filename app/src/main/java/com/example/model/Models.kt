package com.example.model

enum class UserRole(val key: String, val label: String, val shortLabel: String) {
  USER("user", "Delivery Assistant", "DA"),
  ADMIN("admin", "Admin (DIC)", "DIC"),
  SUPERADMIN("superadmin", "Super Admin (RSM)", "RSM");

  companion object {
    fun fromKey(key: String?): UserRole = entries.firstOrNull { it.key == key?.lowercase() } ?: USER
  }
}

enum class AppSuite(val label: String) {
  DELIVERY("Delivery & IOU"),
  OFFICE("Office Bills"),
}

enum class AppTab(val label: String, val suite: AppSuite) {
  DELIVERY_DASHBOARD("Home", AppSuite.DELIVERY),
  DELIVERY_ENTRY("Entry", AppSuite.DELIVERY),
  DELIVERY_HISTORY("Bills", AppSuite.DELIVERY),
  DELIVERY_APPROVED("Approved", AppSuite.DELIVERY),
  DELIVERY_IOU("IOU", AppSuite.DELIVERY),
  DELIVERY_SUMMARY("Summary", AppSuite.DELIVERY),
  DELIVERY_TOPSHEET("Top Sheet", AppSuite.DELIVERY),
  USERS("Users", AppSuite.DELIVERY),
  SETTINGS("Settings", AppSuite.DELIVERY),

  OFFICE_DASHBOARD("Overview", AppSuite.OFFICE),
  OFFICE_LUNCH("Lunch", AppSuite.OFFICE),
  OFFICE_CLEANING("Cleaning", AppSuite.OFFICE),
  OFFICE_DINNER("Dinner", AppSuite.OFFICE),
  OFFICE_HSAB("HSAB", AppSuite.OFFICE),
}

enum class SyncState { CONNECTING, SYNCED, OFFLINE, ERROR }

data class AppUser(
  val key: String,
  val userId: String = "",
  val name: String = "",
  val phone: String = "",
  val depot: String = "Kushtia",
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
