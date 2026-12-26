package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Timezone-safe local date helpers using YYYYMMDD integer keys (e.g., 20261225).
 * Works cleanly on minSdk 24+ without desugaring and guarantees inclusive BETWEEN filtering.
 */
object DateUtils {

    private val MONTH_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val MONTH_FULL = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun toDateKey(year: Int, month1Based: Int, day: Int): Int {
        return year * 10_000 + month1Based * 100 + day
    }

    fun fromCalendar(cal: Calendar): Int {
        return toDateKey(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toCalendar(dateKey: Int): Calendar {
        val year = yearOf(dateKey)
        val month0 = (monthOf(dateKey) - 1).coerceIn(0, 11)
        val day = dayOf(dateKey).coerceIn(1, 31)
        return Calendar.getInstance().apply {
            clear()
            set(year, month0, day, 12, 0, 0)
        }
    }

    fun todayKey(): Int = fromCalendar(Calendar.getInstance())

    fun currentTimeHourMinute(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun yearOf(dateKey: Int): Int = dateKey / 10_000
    fun monthOf(dateKey: Int): Int = (dateKey / 100) % 100
    fun dayOf(dateKey: Int): Int = dateKey % 100

    fun addDays(dateKey: Int, days: Int): Int {
        val cal = toCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return fromCalendar(cal)
    }

    fun addMonths(dateKey: Int, months: Int): Int {
        val cal = toCalendar(dateKey)
        cal.add(Calendar.MONTH, months)
        return fromCalendar(cal)
    }

    fun addYears(dateKey: Int, years: Int): Int {
        val cal = toCalendar(dateKey)
        cal.add(Calendar.YEAR, years)
        return fromCalendar(cal)
    }

    fun advanceRecurringDate(dateKey: Int, frequency: String): Int {
        return when (frequency.uppercase(Locale.US)) {
            "DAILY" -> addDays(dateKey, 1)
            "WEEKLY" -> addDays(dateKey, 7)
            "YEARLY" -> addYears(dateKey, 1)
            else -> addMonths(dateKey, 1)
        }
    }

    fun yesterdayKey(today: Int = todayKey()): Int = addDays(today, -1)

    /** Returns (mondayKey, sundayKey) of the week containing [referenceDateKey]. */
    fun weekRange(referenceDateKey: Int = todayKey()): Pair<Int, Int> {
        val cal = toCalendar(referenceDateKey)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = when (dow) {
            Calendar.SUNDAY -> -6
            else -> Calendar.MONDAY - dow
        }
        cal.add(Calendar.DAY_OF_YEAR, offsetFromMonday)
        val start = fromCalendar(cal)
        cal.add(Calendar.DAY_OF_YEAR, 6)
        val end = fromCalendar(cal)
        return start to end
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, (month1Based - 1).coerceIn(0, 11), 1, 12, 0, 0)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun monthRange(year: Int, month1Based: Int): Pair<Int, Int> {
        val start = toDateKey(year, month1Based, 1)
        val end = toDateKey(year, month1Based, daysInMonth(year, month1Based))
        return start to end
    }

    fun previousMonth(year: Int, month1Based: Int): Pair<Int, Int> {
        return if (month1Based <= 1) (year - 1) to 12 else year to (month1Based - 1)
    }

    fun nextMonth(year: Int, month1Based: Int): Pair<Int, Int> {
        return if (month1Based >= 12) (year + 1) to 1 else year to (month1Based + 1)
    }

    /** Quarter 1..4: Q1 Jan-Mar, Q2 Apr-Jun, Q3 Jul-Sep, Q4 Oct-Dec. */
    fun quarterOfMonth(month1Based: Int): Int = ((month1Based - 1) / 3) + 1

    fun quarterRange(year: Int, quarter: Int): Pair<Int, Int> {
        val q = quarter.coerceIn(1, 4)
        val startMonth = (q - 1) * 3 + 1
        val endMonth = startMonth + 2
        return toDateKey(year, startMonth, 1) to toDateKey(year, endMonth, daysInMonth(year, endMonth))
    }

    fun quarterLabel(quarter: Int): String = when (quarter) {
        1 -> "Q1 (Jan – Mar)"
        2 -> "Q2 (Apr – Jun)"
        3 -> "Q3 (Jul – Sep)"
        else -> "Q4 (Oct – Dec)"
    }

    fun yearRange(year: Int): Pair<Int, Int> = toDateKey(year, 1, 1) to toDateKey(year, 12, 31)

    fun monthShortName(month1Based: Int): String = MONTH_SHORT.getOrElse(month1Based - 1) { "Jan" }
    fun monthFullName(month1Based: Int): String = MONTH_FULL.getOrElse(month1Based - 1) { "January" }

    fun formatMonthYear(year: Int, month1Based: Int): String = "${monthFullName(month1Based)} $year"

    fun formatDisplayDate(dateKey: Int): String {
        val d = dayOf(dateKey)
        val m = monthShortName(monthOf(dateKey))
        val y = yearOf(dateKey)
        return "$d $m $y"
    }

    fun formatDayHeader(dateKey: Int): String {
        val today = todayKey()
        val yesterday = yesterdayKey(today)
        return when (dateKey) {
            today -> "Today · ${formatDisplayDate(dateKey)}"
            yesterday -> "Yesterday · ${formatDisplayDate(dateKey)}"
            else -> {
                val cal = toCalendar(dateKey)
                val dow = SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
                "$dow · ${formatDisplayDate(dateKey)}"
            }
        }
    }

    fun formatShortDay(dateKey: Int): String {
        val cal = toCalendar(dateKey)
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun formatTime(hour24: Int, minute: Int): String {
        val amPm = if (hour24 >= 12) "PM" else "AM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, amPm)
    }

    fun formatTimestamp(epochMillis: Long): String {
        return SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(epochMillis)
    }

    fun epochMillisToDateKey(epochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return fromCalendar(cal)
    }

    fun dateKeyToEpochMillis(dateKey: Int): Long = toCalendar(dateKey).timeInMillis

    fun dateKeyFromUtcPickerMillis(utcMillis: Long): Int {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return toDateKey(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH) + 1,
            utc.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun dateKeyToUtcPickerMillis(dateKey: Int): Long {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(yearOf(dateKey), (monthOf(dateKey) - 1).coerceIn(0, 11), dayOf(dateKey).coerceIn(1, 31))
        }
        return utc.timeInMillis
    }
}
