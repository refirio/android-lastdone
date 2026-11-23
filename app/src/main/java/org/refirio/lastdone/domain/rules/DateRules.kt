package org.refirio.lastdone.domain.rules

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal val RESTORE_PERIOD: Duration = Duration.ofHours(168)

fun restoreDeadline(deletedAt: Instant): Instant = deletedAt.plus(RESTORE_PERIOD)

fun relativeDateText(performedAt: LocalDate?, today: LocalDate): String {
    if (performedAt == null) return "未記録"

    val days = ChronoUnit.DAYS.between(today, performedAt)
    return when {
        days == 0L -> "今日"
        days == -1L -> "昨日"
        days == 1L -> "明日"
        days < 0L -> "${-days}日前"
        else -> "${days}日後"
    }
}
