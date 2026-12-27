package com.example.util

import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

data class FolioDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<FolioDate> {

    override fun compareTo(other: FolioDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun toIsoString(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toMonthDayKey(): String =
        String.format(Locale.US, "%02d-%02d", month, day)

    fun formatShort(): String {
        val monthShort = shortMonthName(month)
        return "$monthShort $day"
    }

    fun formatDisplay(): String {
        val cal = toCalendar()
        val weekday = shortWeekdayName(cal.get(Calendar.DAY_OF_WEEK))
        val monthShort = shortMonthName(month)
        return "$weekday, $monthShort $day, $year"
    }

    fun formatMonthDayYear(): String = "${fullMonthName(month)} $day, $year"

    fun dayOfWeekShort(): String = shortWeekdayName(toCalendar().get(Calendar.DAY_OF_WEEK))

    fun toYearMonth(): FolioYearMonth = FolioYearMonth(year, month)

    fun toCalendar(hour: Int = 9, minute: Int = 0): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    fun toEpochMillis(timeHHmm: String): Long {
        val (h, m) = parseTime(timeHHmm)
        return toCalendar(h, m).timeInMillis
    }

    companion object {
        private val ISO_REGEX = Regex("^(\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])$")
        private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

        fun today(): FolioDate {
            val cal = Calendar.getInstance()
            return FolioDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromEpochMillis(millis: Long): FolioDate {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return FolioDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun parseOrNull(iso: String?): FolioDate? {
            if (iso.isNullOrBlank()) return null
            val match = ISO_REGEX.matchEntire(iso.trim()) ?: return null
            val y = match.groupValues[1].toIntOrNull() ?: return null
            val m = match.groupValues[2].toIntOrNull() ?: return null
            val d = match.groupValues[3].toIntOrNull() ?: return null
            val maxDay = FolioYearMonth(y, m).daysInMonth()
            return if (d in 1..maxDay) FolioDate(y, m, d) else null
        }

        fun isValidTime24(raw: String?): Boolean = raw != null && TIME_REGEX.matches(raw.trim())

        fun parseTime(timeHHmm: String): Pair<Int, Int> {
            val match = TIME_REGEX.matchEntire(timeHHmm.trim()) ?: return 9 to 0
            return match.groupValues[1].toInt() to match.groupValues[2].toInt()
        }

        fun formatTime24(hour: Int, minute: Int): String =
            String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

        fun formatTime12(timeHHmm: String): String {
            val (h, m) = parseTime(timeHHmm)
            val period = if (h < 12) "AM" else "PM"
            val hour12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return String.format(Locale.US, "%d:%02d %s", hour12, m, period)
        }

        fun shortMonthName(month: Int): String {
            val names = DateFormatSymbols.getInstance(Locale.getDefault()).shortMonths
            return names.getOrNull((month - 1).coerceIn(0, 11)) ?: "Jan"
        }

        fun fullMonthName(month: Int): String {
            val names = DateFormatSymbols.getInstance(Locale.getDefault()).months
            return names.getOrNull((month - 1).coerceIn(0, 11)) ?: "January"
        }

        fun shortWeekdayName(calDayOfWeek: Int): String {
            val names = DateFormatSymbols.getInstance(Locale.getDefault()).shortWeekdays
            return names.getOrNull(calDayOfWeek.coerceIn(1, 7)) ?: "Sun"
        }

        fun nextTriggerEpochForRecurrence(
            dateIso: String,
            timeHHmm: String,
            isYearly: Boolean,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val base = parseOrNull(dateIso) ?: today()
            val (h, m) = parseTime(timeHHmm)
            val candidate = base.toCalendar(h, m)
            if (!isYearly || candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val next = Calendar.getInstance().apply {
                set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
                set(Calendar.MONTH, base.month - 1)
                val maxDay = FolioYearMonth(nowCal.get(Calendar.YEAR), base.month).daysInMonth()
                set(Calendar.DAY_OF_MONTH, base.day.coerceAtMost(maxDay))
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (next.timeInMillis <= nowMillis) {
                val nextYear = nowCal.get(Calendar.YEAR) + 1
                next.set(Calendar.YEAR, nextYear)
                val maxDay = FolioYearMonth(nextYear, base.month).daysInMonth()
                next.set(Calendar.DAY_OF_MONTH, base.day.coerceAtMost(maxDay))
            }
            return next.timeInMillis
        }
    }
}

data class FolioYearMonth(
    val year: Int,
    val month: Int // 1..12
) {
    fun plusMonths(delta: Int): FolioYearMonth {
        val total = year * 12 + (month - 1) + delta
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        return FolioYearMonth(newYear, newMonth)
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Returns 0 for Sunday through 6 for Saturday. */
    fun firstDayOfWeekOffset(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun formatTitle(): String = "${FolioDate.fullMonthName(month)} $year"

    /** Fixed 42-slot or tight 35-slot grid where nulls represent leading/trailing blanks. */
    fun buildCalendarCells(): List<FolioDate?> {
        val offset = firstDayOfWeekOffset()
        val days = daysInMonth()
        val totalCells = ((offset + days + 6) / 7) * 7
        return List(totalCells) { index ->
            val dayNumber = index - offset + 1
            if (dayNumber in 1..days) FolioDate(year, month, dayNumber) else null
        }
    }
}
