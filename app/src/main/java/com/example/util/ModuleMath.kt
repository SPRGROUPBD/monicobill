package com.example.util

import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttHoliday
import com.example.model.AttStaffUser
import com.example.model.HonDoctor
import com.example.model.HonSlab
import java.util.Calendar
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

object ModuleMath {
  private val MONTHS_SHORT = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

  // ---- ATTENDANCE MATH ----

  data class ResolvedAttCell(
    val day: Int,
    val dateStr: String,
    val status: String,
    val inTime: String = "",
    val outTime: String = "",
    val approved: Boolean = true,
    val isLate: Boolean = false,
    val isFull: Boolean = false,
    val noOutPending: Boolean = false,
    val isAuto: Boolean = false,
    val isFri: Boolean = false,
    val isHol: Boolean = false,
    val hasRec: Boolean = false,
    val holidayName: String = "",
    val inLocation: String = "",
    val outLocation: String = "",
    val image: String = "",
  )

  data class StaffMonthStats(
    val daysInMonth: Int,
    val present: Int,
    val absent: Int,
    val tour: Int,
    val leave: Int,
    val holiday: Int,
    val lateCount: Int,
    val incomplete: Int,
    val basicSalary: Double,
    val dailyRate: Double,
    val absentDeduction: Double,
    val letDeductDays: Int,
    val letDeductAmount: Double,
    val netSalary: Double,
    val cells: List<ResolvedAttCell>,
  )

  fun formatTime12(t: String): String {
    if (t.isBlank()) return ""
    val parts = t.split(":")
    val hRaw = parts.getOrNull(0)?.toIntOrNull() ?: return t
    val m = parts.getOrNull(1)?.take(2)?.padStart(2, '0') ?: "00"
    val ap = if (hRaw >= 12) "PM" else "AM"
    val h = when (val mod = hRaw % 12) {
      0 -> 12
      else -> mod
    }
    return "$h:$m $ap"
  }

  fun formatTime12Compact(t: String): String {
    if (t.isBlank()) return ""
    val parts = t.split(":")
    val hRaw = parts.getOrNull(0)?.toIntOrNull() ?: return t
    val m = parts.getOrNull(1)?.take(2)?.padStart(2, '0') ?: "00"
    val ap = if (hRaw >= 12) "p" else "a"
    val h = when (val mod = hRaw % 12) {
      0 -> 12
      else -> mod
    }
    return "$h:$m$ap"
  }

  fun formatPrintDate(ds: String): String {
    if (ds.isBlank()) return ""
    val p = ds.split("-")
    return if (p.size == 3) "${p[2]}/${p[1]}/${p[0]}" else ds
  }

  fun daysInMonth(ym: String): Int {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: return 30
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return 30
    if (m !in 1..12) return 30
    val cal = Calendar.getInstance()
    cal.set(y, m - 1, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }

  fun isFriday(dateIso: String): Boolean {
    val parts = dateIso.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: return false
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return false
    val d = parts.getOrNull(2)?.toIntOrNull() ?: return false
    val cal = Calendar.getInstance()
    cal.set(y, m - 1, d)
    return cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
  }

  fun resolveAttCell(
    staff: AttStaffUser,
    dateStr: String,
    day: Int,
    todayIso: String,
    config: AttConfig,
    holidayMap: Map<String, String>,
    attByDate: Map<String, Map<String, AttDayRecord>>,
  ): ResolvedAttCell {
    val rec = attByDate[dateStr]?.get(staff.uid)
    val customHol = holidayMap[dateStr].orEmpty()
    val fri = isFriday(dateStr)
    val isHol = customHol.isNotBlank() || fri
    val holName = customHol.ifBlank { if (fri) "Friday" else "" }

    if (staff.joinDate.isNotBlank() && dateStr < staff.joinDate) {
      return ResolvedAttCell(day = day, dateStr = dateStr, status = "", isAuto = true, isFri = fri, isHol = isHol, holidayName = holName)
    }

    if (rec != null && rec.status.isNotBlank()) {
      val lateTime = config.lateTime.ifBlank { "09:10" }
      val isLate = (rec.status == "P" || rec.status == "T") && rec.inTime.isNotBlank() && rec.inTime > lateTime
      val isFull = rec.approved && rec.status !in listOf("L", "H") && rec.inTime.isNotBlank() && rec.outTime.isNotBlank()
      val noOutPending = !isFull && (rec.status == "P" || rec.status == "T") && rec.outTime.isBlank()
      return ResolvedAttCell(
        day = day,
        dateStr = dateStr,
        status = rec.status,
        inTime = rec.inTime,
        outTime = rec.outTime,
        approved = rec.approved,
        isLate = isLate,
        isFull = isFull,
        noOutPending = noOutPending,
        isAuto = false,
        isFri = fri,
        isHol = isHol,
        hasRec = true,
        holidayName = holName,
        inLocation = rec.inLocation,
        outLocation = rec.outLocation,
        image = rec.image,
      )
    }

    if (!staff.active) {
      return ResolvedAttCell(day = day, dateStr = dateStr, status = if (isHol) "H" else "", approved = true, isAuto = true, isFri = fri, isHol = isHol, holidayName = holName)
    }
    if (dateStr > todayIso) return ResolvedAttCell(day = day, dateStr = dateStr, status = "", isAuto = true, isFri = fri, isHol = isHol, holidayName = holName)
    if (isHol) {
      return ResolvedAttCell(day = day, dateStr = dateStr, status = "H", approved = true, isAuto = true, isFri = fri, isHol = true, holidayName = holName)
    }
    return ResolvedAttCell(day = day, dateStr = dateStr, status = "A", approved = true, isAuto = true, isFri = false, isHol = false)
  }

  fun computeStaffMonthStats(
    staff: AttStaffUser,
    ym: String,
    todayIso: String,
    config: AttConfig,
    holidays: List<AttHoliday>,
    attByDate: Map<String, Map<String, AttDayRecord>>,
  ): StaffMonthStats {
    val holidayMap = holidays.associate { it.date to it.name }
    val days = daysInMonth(ym)
    var p = 0; var a = 0; var t = 0; var l = 0; var h = 0; var let = 0; var inc = 0
    val cells = mutableListOf<ResolvedAttCell>()
    for (d in 1..days) {
      val dateStr = "$ym-${d.toString().padStart(2, '0')}"
      val c = resolveAttCell(staff, dateStr, d, todayIso, config, holidayMap, attByDate)
      cells.add(c)
      if (c.isFull) {
        p++
      } else if (c.status in listOf("P", "A", "T", "L", "H")) {
        if (staff.active || c.hasRec || c.status == "H") {
          when (c.status) {
            "P" -> p++
            "A" -> a++
            "T" -> t++
            "L" -> l++
            "H" -> h++
          }
        }
      }
      if (c.isLate) let++
      if (c.noOutPending) inc++
    }
    val basic = staff.salary
    val dailyRate = if (days > 0) round(basic / days) else 0.0
    val absentDeduct = round(dailyRate * a)
    val letDeductDays = let / 3
    val letDeductAmount = round(dailyRate * letDeductDays)
    val netSalary = max(0.0, basic - absentDeduct - letDeductAmount)
    return StaffMonthStats(
      daysInMonth = days,
      present = p,
      absent = a,
      tour = t,
      leave = l,
      holiday = h,
      lateCount = let,
      incomplete = inc,
      basicSalary = basic,
      dailyRate = dailyRate,
      absentDeduction = absentDeduct,
      letDeductDays = letDeductDays,
      letDeductAmount = letDeductAmount,
      netSalary = netSalary,
      cells = cells,
    )
  }

  // ---- DAMAGE & REPACKING MATH ----

  fun calcBatchMfgExp(batchStr: String): Pair<String, String> {
    val clean = batchStr.filter { it.isDigit() }
    if (clean.length != 6) return "" to ""
    val dd = clean.substring(0, 2).toIntOrNull() ?: return "" to ""
    val mm = clean.substring(2, 4).toIntOrNull() ?: return "" to ""
    val yy = 2000 + (clean.substring(4, 6).toIntOrNull() ?: return "" to "")
    if (mm !in 1..12 || dd !in 1..31) return "" to ""
    val mfg = "${MONTHS_SHORT[mm - 1]}-${yy.toString().takeLast(2)}"
    val cal = Calendar.getInstance()
    cal.set(yy + 2, mm - 1, 1)
    cal.add(Calendar.MONTH, -1)
    val exp = "${MONTHS_SHORT[cal.get(Calendar.MONTH)]}-${cal.get(Calendar.YEAR).toString().takeLast(2)}"
    return mfg to exp
  }

  fun nextDmgRef(depotCode: String, type: String, refR: Int, refD: Int): String {
    val code = depotCode.ifBlank { "KS" }.uppercase()
    val yr = Calendar.getInstance().get(Calendar.YEAR)
    val nextNum = (if (type == "damage") refD else refR) + 1
    return "MPL$code/${if (type == "damage") "D" else "R"}/$yr/${nextNum.toString().padStart(3, '0')}"
  }

  // ---- HONORARIUM MATH ----

  fun prevMonthIso(ym: String): String {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: return ym
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return ym
    val cal = Calendar.getInstance()
    cal.set(y, m - 1, 1)
    cal.add(Calendar.MONTH, -1)
    return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
  }

  fun doctorMpoForMonth(doc: HonDoctor, ym: String): String {
    if (doc.mpoHistory.isEmpty()) return doc.assignedMpoId
    val endIso = "$ym-${daysInMonth(ym).toString().padStart(2, '0')}"
    var mpoId = doc.assignedMpoId
    doc.mpoHistory.sortedBy { it.date }.forEach { h ->
      if (h.date <= endIso && h.newMpoId.isNotBlank()) mpoId = h.newMpoId
    }
    return mpoId
  }

  fun calcCommissionAndVat(amount: Double, slabs: List<HonSlab>): Pair<Double, Double> {
    if (amount <= 0.0) return 0.0 to 0.0
    val match = slabs.firstOrNull { amount >= it.min && amount <= it.max } ?: slabs.lastOrNull()
    val comm = match?.commission ?: 0.0
    val vat = round(comm * 0.15 * 100.0) / 100.0
    return comm to vat
  }

  fun calcEarnedHonorarium(sales: Double, qualifiedLimit: Double = 80000.0): Double {
    if (sales < qualifiedLimit) return 0.0
    return 2000.0 + floor(max(0.0, sales - 80000.0) / 10000.0) * 1000.0
  }
}
