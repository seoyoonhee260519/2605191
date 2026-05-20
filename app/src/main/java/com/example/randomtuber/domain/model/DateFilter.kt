package com.example.randomtuber.domain.model

sealed class DateFilter {
    object All : DateFilter()

    data class LastNDays(val days: Int) : DateFilter()

    data class YearRange(val startYear: Int, val endYear: Int) : DateFilter()

    data class Custom(val startMillis: Long, val endMillis: Long) : DateFilter()

    fun toMillisRange(now: Long = System.currentTimeMillis()): LongRange? = when (this) {
        is All -> null
        is LastNDays -> (now - days * 24L * 60 * 60 * 1000)..now
        is YearRange -> {
            val zone = java.time.ZoneId.systemDefault()
            val start = java.time.LocalDate.of(startYear, 1, 1)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val end = java.time.LocalDate.of(endYear, 12, 31)
                .atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
            start..end
        }
        is Custom -> startMillis..endMillis
    }
}
