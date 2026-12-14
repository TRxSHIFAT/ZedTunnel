package dev.cluvex.zedsecure.domain.usage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object UsageClock {
    var nowMillis: () -> Long = { 0L }
    var offsetMillis: () -> Long = { 0L }

    fun today(): Int = UsageCalendar.epochDay(nowMillis(), offsetMillis())
}

object UsageLedger {
    private val _days = MutableStateFlow<Map<Int, DayUsage>>(emptyMap())
    val days: StateFlow<Map<Int, DayUsage>> = _days.asStateFlow()

    var persist: () -> Unit = {}

    fun load(text: String) {
        _days.value = UsageCodec.decode(text)
    }

    fun encode(): String = UsageCodec.encode(_days.value)

    fun record(down: Long, up: Long) {
        if (down <= 0 && up <= 0) return
        _days.update { UsageCodec.add(it, UsageClock.today(), DayUsage(down, up)) }
    }

    /** Merges a backup by taking the larger figure per day, so restoring twice never doubles it. */
    fun restore(text: String) {
        val saved = UsageCodec.decode(text)
        if (saved.isEmpty()) return
        _days.update { current ->
            current + saved.mapValues { (day, old) ->
                val now = current[day] ?: DayUsage()
                DayUsage(maxOf(now.down, old.down), maxOf(now.up, old.up))
            }
        }
        persist()
    }

    fun clear() {
        _days.value = emptyMap()
        persist()
    }
}
