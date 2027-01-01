package com.example.util

import com.example.model.CleaningBill
import com.example.model.HolidayInfo
import com.example.model.HsabBill
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

object Formatters {
  private val monthNamesFull = arrayOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
  )
  private val monthNamesShort = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
  )
  private val currencyFormat = DecimalFormat("#,##,##0.00")
  private val intFormat = DecimalFormat("#,##,##0")

  fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  fun currentMonthIso(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

  fun sanitizeKey(raw: String): String = raw.replace(Regex("[.#$\\[\\]/]"), "_")

  fun newId(prefix: String = ""): String {
    val raw = System.currentTimeMillis().toString(36) + UUID.randomUUID().toString().replace("-", "").take(6)
    return if (prefix.isBlank()) raw else "${prefix}_$raw"
  }

  fun fmtMoney(value: Double): String = currencyFormat.format(value)

  fun fmtWhole(value: Double): String = intFormat.format(value)

  fun fmtMonthLabel(ym: String): String {
    if (ym.isBlank()) return "All Time"
    val parts = ym.split("-")
    if (parts.size < 2) return ym
    val m = parts[1].toIntOrNull() ?: return ym
    return if (m in 1..12) "${monthNamesShort[m - 1]}-${parts[0]}" else ym
  }

  fun fmtMonthFullShortYear(year: Int, month1Based: Int): String {
    val m = month1Based.coerceIn(1, 12)
    return "${monthNamesFull[m - 1]}-${year.toString().takeLast(2)}"
  }

  fun fmtMonthFromYm(ym: String): String {
    val parts = ym.split("-")
    if (parts.size < 2) return ym
    val y = parts[0].toIntOrNull() ?: return ym
    val m = parts[1].toIntOrNull() ?: return ym
    return fmtMonthFullShortYear(y, m)
  }

  fun fmtDateDisplay(ds: String): String {
    if (ds.isBlank()) return "-"
    val p = ds.split("-")
    if (p.size == 3 && p[0].length == 4) {
      val m = p[1].toIntOrNull() ?: return ds
      val d = p[2].toIntOrNull() ?: return ds
      val mName = if (m in 1..12) monthNamesShort[m - 1] else p[1]
      return "$d-$mName-${p[0]}"
    }
    return ds
  }

  fun fmtDateShort(ds: String): String {
    if (ds.isBlank()) return "-"
    val p = ds.split("-")
    return if (p.size == 3 && p[0].length == 4) "${p[2]}-${p[1]}-${p[0]}" else ds
  }

  fun toIsoDate(ds: String): String {
    val s = ds.trim()
    if (s.isBlank()) return ""
    val mIso = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(s)
    if (mIso != null) {
      val (y, m, d) = mIso.destructured
      return "${y}-${m.padStart(2, '0')}-${d.padStart(2, '0')}"
    }
    val mDmy = Regex("^(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4})$").find(s)
    if (mDmy != null) {
      val (d, m, y) = mDmy.destructured
      return "${y}-${m.padStart(2, '0')}-${d.padStart(2, '0')}"
    }
    return s
  }

  fun extractYearMonth(dateStr: String): Pair<String, String> {
    if (dateStr.isBlank()) {
      val cur = currentMonthIso().split("-")
      return cur[0] to cur[1]
    }
    val parts = dateStr.split("-", "/", ".")
    if (parts.size == 3) {
      return when {
        parts[0].length == 4 -> parts[0] to parts[1].padStart(2, '0')
        parts[2].length == 4 -> parts[2] to parts[1].padStart(2, '0')
        else -> {
          val cur = currentMonthIso().split("-")
          cur[0] to cur[1]
        }
      }
    }
    val cur = currentMonthIso().split("-")
    return cur[0] to cur[1]
  }

  fun isDateInMonth(dateStr: String, monthYm: String): Boolean {
    if (monthYm.isBlank()) return true
    if (dateStr.isBlank()) return false
    val (y, m) = extractYearMonth(dateStr)
    return "$y-$m" == monthYm
  }

  fun daysAndFridaysInMonth(ym: String): Pair<Int, Int> {
    val parts = ym.split("-")
    if (parts.size < 2) return 30 to 4
    val yr = parts[0].toIntOrNull() ?: return 30 to 4
    val mo = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
    val cal = Calendar.getInstance()
    cal.set(yr, mo - 1, 1)
    val total = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    var fridays = 0
    for (d in 1..total) {
      cal.set(yr, mo - 1, d)
      if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) fridays++
    }
    return total to fridays
  }

  fun isFriday(dateIso: String): Boolean {
    val p = dateIso.split("-")
    if (p.size != 3) return false
    val cal = Calendar.getInstance()
    val y = p[0].toIntOrNull() ?: return false
    val m = (p[1].toIntOrNull() ?: return false) - 1
    val d = p[2].toIntOrNull() ?: return false
    cal.set(y, m, d)
    return cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
  }

  fun dayOfWeekShort(dateIso: String): String {
    val p = dateIso.split("-")
    if (p.size != 3) return ""
    val cal = Calendar.getInstance()
    val y = p[0].toIntOrNull() ?: return ""
    val m = (p[1].toIntOrNull() ?: return "") - 1
    val d = p[2].toIntOrNull() ?: return ""
    cal.set(y, m, d)
    return SimpleDateFormat("EEE", Locale.US).format(cal.time)
  }

  fun monthNames(): List<String> = monthNamesFull.toList()

  fun monthIndexFromDate(dateIso: String): Int {
    val p = dateIso.split("-")
    if (p.size == 3) {
      val m = p[1].toIntOrNull()
      if (m != null && m in 1..12) return m - 1
    }
    return Calendar.getInstance().get(Calendar.MONTH)
  }

  fun daysAgo(dateIso: String): Long {
    return try {
      val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val d = sdf.parse(dateIso) ?: return 0
      val diff = System.currentTimeMillis() - d.time
      (diff / 86_400_000L).coerceAtLeast(0L)
    } catch (_: Exception) {
      0L
    }
  }

  fun generateCleaningBillNo(dateIso: String, existing: List<CleaningBill>): String {
    val (yStr, mStr) = extractYearMonth(dateIso)
    val yearInt = yStr.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val prefix = "KSOCB$yStr$mStr"
    var maxSerial = 0
    existing.forEach { b ->
      val bn = b.billNo
      if (bn.startsWith("KSOCB") && bn.length >= 13) {
        val by = bn.substring(5, 9).toIntOrNull()
        if (by == yearInt) {
          bn.substring(11).split("+").forEach { part ->
            val s = part.toIntOrNull()
            if (s != null && s > maxSerial) maxSerial = s
          }
        }
      }
    }
    return prefix + (maxSerial + 1).toString().padStart(2, '0')
  }

  fun generateHsabBillNo(dateIso: String, existing: List<HsabBill>): String {
    val (yStr, mStr) = extractYearMonth(dateIso)
    val yearInt = yStr.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val prefix = "KSHDAB$yStr$mStr"
    var maxSerial = 0
    existing.forEach { b ->
      val bn = b.billNo
      if (bn.startsWith("KSHDAB") && bn.length >= 14) {
        val by = bn.substring(6, 10).toIntOrNull()
        if (by == yearInt) {
          val s = bn.substring(12).toIntOrNull()
          if (s != null && s > maxSerial) maxSerial = s
        }
      }
    }
    return prefix + (maxSerial + 1).toString().padStart(2, '0')
  }

  fun fallbackBdHolidays(year: Int): List<HolidayInfo> {
    val fixed = listOf(
      Triple(2, 21, "Mother Language Day"),
      Triple(3, 26, "Independence Day"),
      Triple(4, 14, "Bengali New Year"),
      Triple(5, 1, "May Day"),
      Triple(12, 16, "Victory Day"),
      Triple(12, 25, "Christmas Day"),
    )
    val variable = when (year) {
      2025 -> listOf(
        Triple(2, 15, "Shab-e-Barat"),
        Triple(3, 28, "Shab-e-Qadr"),
        Triple(3, 31, "Eid ul-Fitr"),
        Triple(4, 1, "Eid ul-Fitr (Day 2)"),
        Triple(4, 2, "Eid ul-Fitr (Day 3)"),
        Triple(5, 12, "Buddha Purnima"),
        Triple(6, 7, "Eid ul-Adha"),
        Triple(6, 8, "Eid ul-Adha (Day 2)"),
        Triple(6, 9, "Eid ul-Adha (Day 3)"),
        Triple(7, 6, "Ashura"),
        Triple(9, 5, "Eid-e-Miladunnabi"),
        Triple(10, 2, "Durga Puja"),
      )
      2026 -> listOf(
        Triple(2, 4, "Shab-e-Barat"),
        Triple(3, 17, "Shab-e-Qadr"),
        Triple(3, 20, "Eid ul-Fitr (Day 1)"),
        Triple(3, 21, "Eid ul-Fitr (Day 2)"),
        Triple(3, 22, "Eid ul-Fitr (Day 3)"),
        Triple(5, 1, "Buddha Purnima"),
        Triple(5, 27, "Eid ul-Adha (Day 1)"),
        Triple(5, 28, "Eid ul-Adha (Day 2)"),
        Triple(5, 29, "Eid ul-Adha (Day 3)"),
        Triple(6, 26, "Ashura"),
        Triple(8, 26, "Eid-e-Miladunnabi"),
        Triple(10, 21, "Durga Puja"),
      )
      else -> emptyList()
    }
    return (fixed + variable).map { (m, d, n) ->
      HolidayInfo(
        date = "$year-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}",
        name = n,
      )
    }.sortedBy { it.date }
  }

  private fun convertToWords(n: Long): String {
    if (n == 0L) return "Zero"
    if (n < 0L) return "Minus ${convertToWords(-n)}"
    val ones = arrayOf(
      "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
      "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
    )
    val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")
    return when {
      n < 20 -> ones[n.toInt()]
      n < 100 -> tens[(n / 10).toInt()] + if (n % 10 != 0L) " ${ones[(n % 10).toInt()]}" else ""
      n < 1000 -> "${ones[(n / 100).toInt()]} Hundred" + if (n % 100 != 0L) " and ${convertToWords(n % 100)}" else ""
      n < 100_000 -> "${convertToWords(n / 1000)} Thousand" + if (n % 1000 != 0L) " ${convertToWords(n % 1000)}" else ""
      n < 10_000_000 -> "${convertToWords(n / 100_000)} Lakh" + if (n % 100_000 != 0L) " ${convertToWords(n % 100_000)}" else ""
      else -> "${convertToWords(n / 10_000_000)} Crore" + if (n % 10_000_000 != 0L) " ${convertToWords(n % 10_000_000)}" else ""
    }
  }

  fun takaInWords(amount: Double): String {
    if (amount <= 0.0) return "Zero Taka Only"
    val parts = String.format(Locale.US, "%.2f", amount).split(".")
    val taka = parts[0].toLongOrNull() ?: 0L
    val paisa = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val sb = StringBuilder(convertToWords(taka)).append(" Taka")
    if (paisa > 0) sb.append(" and ").append(convertToWords(paisa.toLong())).append(" Paisa")
    return sb.append(" Only").toString()
  }

  fun hashPassword(plain: String, salt: String = "monico_bms_v2"): String {
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = md.digest("$salt:$plain".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diff = 0
    for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
    return diff == 0
  }

  fun isSafeHttpUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.trim().lowercase(Locale.US)
    return lower.startsWith("https://") || lower.startsWith("http://")
  }

  fun escapeHtml(raw: String?): String {
    if (raw.isNullOrEmpty()) return ""
    return raw
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&#39;")
  }

  fun initials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
      parts.isEmpty() -> "?"
      parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
      else -> "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
    }
  }
}
