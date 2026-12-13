package dev.cluvex.zedsecure.domain.usage

data class DayUsage(val down: Long = 0, val up: Long = 0) {
    val total: Long get() = down + up
    operator fun plus(other: DayUsage) = DayUsage(down + other.down, up + other.up)
}

enum class UsageRange { Day, Week, Month }

data class UsageBucket(val startDay: Int, val usage: DayUsage)

object UsageCalendar {
    data class Date(val year: Int, val month: Int, val day: Int)

    fun epochDay(millis: Long, offsetMillis: Long): Int = (millis + offsetMillis).floorDiv(86_400_000L).toInt()

    fun dateOf(epochDay: Int): Date {
        val z = epochDay + 719468
        val era = z.floorDiv(146097)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val month = if (mp < 10) mp + 3 else mp - 9
        return Date(yoe + era * 400 + if (month <= 2) 1 else 0, month, doy - (153 * mp + 2) / 5 + 1)
    }

    fun epochDayOf(year: Int, month: Int, day: Int): Int {
        val y = if (month <= 2) year - 1 else year
        val era = y.floorDiv(400)
        val yoe = y - era * 400
        val doy = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
    }

    // 1970-01-01 was a Thursday; weeks start on Monday.
    fun weekStart(epochDay: Int): Int = epochDay - (epochDay + 3).mod(7)

    fun monthStart(epochDay: Int, add: Int = 0): Int {
        val date = dateOf(epochDay)
        val months = date.year * 12 + (date.month - 1) + add
        return epochDayOf(months.floorDiv(12), months.mod(12) + 1, 1)
    }
}

object UsageStats {
    fun series(days: Map<Int, DayUsage>, range: UsageRange, today: Int): List<UsageBucket> {
        val starts = when (range) {
            UsageRange.Day -> (13 downTo 0).map { today - it }
            UsageRange.Week -> (7 downTo 0).map { UsageCalendar.weekStart(today) - it * 7 }
            UsageRange.Month -> (11 downTo 0).map { UsageCalendar.monthStart(today, -it) }
        }
        return starts.map { start ->
            val end = when (range) {
                UsageRange.Day -> start + 1
                UsageRange.Week -> start + 7
                UsageRange.Month -> UsageCalendar.monthStart(start, 1)
            }
            var sum = DayUsage()
            for (day in start until end) days[day]?.let { sum += it }
            UsageBucket(start, sum)
        }
    }
}

object UsageCodec {
    private const val HEADER = "v1"
    private const val KEEP_DAYS = 800

    fun decode(text: String): Map<Int, DayUsage> {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return emptyMap()
        return lines.drop(1).mapNotNull { line ->
            val parts = line.trim().split(',')
            if (parts.size != 3) return@mapNotNull null
            val day = parts[0].toIntOrNull() ?: return@mapNotNull null
            val down = parts[1].toLongOrNull() ?: return@mapNotNull null
            val up = parts[2].toLongOrNull() ?: return@mapNotNull null
            day to DayUsage(down, up)
        }.toMap()
    }

    fun encode(days: Map<Int, DayUsage>): String = buildString {
        append(HEADER).append('\n')
        days.keys.sorted().forEach { day ->
            val usage = days.getValue(day)
            append(day).append(',').append(usage.down).append(',').append(usage.up).append('\n')
        }
    }

    fun add(days: Map<Int, DayUsage>, day: Int, delta: DayUsage): Map<Int, DayUsage> {
        val next = days.filterKeys { it > day - KEEP_DAYS }.toMutableMap()
        next[day] = (next[day] ?: DayUsage()) + delta
        return next
    }
}
