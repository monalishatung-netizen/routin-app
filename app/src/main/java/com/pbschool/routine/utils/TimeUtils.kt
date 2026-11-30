package com.pbschool.routine.utils

import com.pbschool.routine.model.PeriodSlotDraft
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeUtils {
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val time12Formatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val dateDisplayFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH)
    private val dateIsoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val clockDisplayFormatter = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH)

    fun parseTimeMinutes(timeStr: String): Int? {
        val trimmed = timeStr.trim()
        return runCatching {
            val t = LocalTime.parse(trimmed, time24Formatter)
            t.hour * 60 + t.minute
        }.recoverCatching {
            val upper = trimmed.uppercase(Locale.ENGLISH)
            val t = LocalTime.parse(upper, DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
            t.hour * 60 + t.minute
        }.recoverCatching {
            val upper = trimmed.uppercase(Locale.ENGLISH)
            val t = LocalTime.parse(upper, time12Formatter)
            t.hour * 60 + t.minute
        }.getOrNull()
    }

    fun formatMinutes24(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.ENGLISH, "%02d:%02d", h, m)
    }

    fun formatMinutes12(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val t = LocalTime.of(clamped / 60, clamped % 60)
        return t.format(time12Formatter)
    }

    fun format24To12(time24: String): String {
        val mins = parseTimeMinutes(time24) ?: return time24
        return formatMinutes12(mins)
    }

    /**
     * Automatically calculates equal period timings between schoolOpen and schoolClose,
     * inserting the tiffin break after [tiffinAfterPeriod] (e.g. after period 4).
     */
    fun calculateAutomaticPeriods(
        openTime: String,
        closeTime: String,
        periodCount: Int,
        tiffinStartTime: String,
        tiffinEndTime: String,
        tiffinAfterPeriod: Int
    ): List<PeriodSlotDraft> {
        val openMin = parseTimeMinutes(openTime) ?: (11 * 60)
        val closeMin = parseTimeMinutes(closeTime) ?: (16 * 60)
        val tiffinStart = parseTimeMinutes(tiffinStartTime) ?: (13 * 60 + 20)
        val tiffinEnd = parseTimeMinutes(tiffinEndTime) ?: (13 * 60 + 50)
        val count = periodCount.coerceIn(1, 14)

        val tiffinDuration = (tiffinEnd - tiffinStart).coerceAtLeast(0)
        val totalSchoolSpan = (closeMin - openMin).coerceAtLeast(count * 15)
        val teachingSpan = (totalSchoolSpan - tiffinDuration).coerceAtLeast(count * 15)
        val baseDuration = teachingSpan / count
        var remainder = teachingSpan % count

        val slots = mutableListOf<PeriodSlotDraft>()
        var cursor = openMin
        for (p in 1..count) {
            val extra = if (remainder > 0) {
                remainder -= 1
                1
            } else 0
            val dur = baseDuration + extra
            val pStart = cursor
            val pEnd = pStart + dur
            slots.add(
                PeriodSlotDraft(
                    periodNumber = p,
                    startTime = formatMinutes24(pStart),
                    endTime = formatMinutes24(pEnd)
                )
            )
            cursor = pEnd
            if (p == tiffinAfterPeriod && tiffinDuration > 0) {
                cursor += tiffinDuration
            }
        }
        return slots
    }

    fun calculateAutomaticTiffinTimes(
        openTime: String,
        closeTime: String,
        periodCount: Int,
        tiffinAfterPeriod: Int,
        tiffinMinutes: Int = 30
    ): Pair<String, String> {
        val openMin = parseTimeMinutes(openTime) ?: (11 * 60)
        val closeMin = parseTimeMinutes(closeTime) ?: (16 * 60)
        val count = periodCount.coerceIn(1, 14)
        val teachingSpan = (closeMin - openMin - tiffinMinutes).coerceAtLeast(count * 15)
        val perPeriod = teachingSpan / count
        val start = openMin + (tiffinAfterPeriod.coerceIn(1, count) * perPeriod)
        val end = start + tiffinMinutes
        return formatMinutes24(start) to formatMinutes24(end)
    }

    fun todayIso(): String = LocalDate.now().format(dateIsoFormatter)

    fun currentDayFullName(): String {
        return when (LocalDate.now().dayOfWeek) {
            DayOfWeek.MONDAY -> "Monday"
            DayOfWeek.TUESDAY -> "Tuesday"
            DayOfWeek.WEDNESDAY -> "Wednesday"
            DayOfWeek.THURSDAY -> "Thursday"
            DayOfWeek.FRIDAY -> "Friday"
            DayOfWeek.SATURDAY -> "Saturday"
            DayOfWeek.SUNDAY -> "Sunday"
        }
    }

    fun formatDateDisplay(date: LocalDate = LocalDate.now()): String =
        date.format(dateDisplayFormatter)

    fun formatCurrentClock(time: LocalTime = LocalTime.now()): String =
        time.format(clockDisplayFormatter)

    fun parseClassNumericLevel(className: String): Int? {
        val upper = className.uppercase(Locale.ENGLISH).trim()
        val romanMap = mapOf(
            "XII" to 12, "XI" to 11, "X" to 10, "IX" to 9,
            "VIII" to 8, "VII" to 7, "VI" to 6, "V" to 5,
            "IV" to 4, "III" to 3, "II" to 2, "I" to 1
        )
        val digits = Regex("""\b(1[0-2]|[1-9])\b""").find(upper)?.value?.toIntOrNull()
        if (digits != null) return digits
        for ((roman, num) in romanMap) {
            if (Regex("""\b$roman\b""").containsMatchIn(upper)) {
                return num
            }
        }
        return if (upper.contains("NURSERY") || upper.contains("KG") || upper.contains("PP") || upper.contains("PRIMARY")) {
            1
        } else null
    }
}
