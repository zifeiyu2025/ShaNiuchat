package com.shaniuchat.android.feature.sessions

import com.shaniuchat.android.domain.model.Session
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 会话分组键。
 *
 * 分桶规则与官方一致：置顶单列一组，其余按更新时间分为
 * 今天 / 昨天 / 7 天内 / 30 天内，更早的按月归档（如「2026年4月」）。
 */
sealed interface SessionGroupKey {
    data object Pinned : SessionGroupKey
    data object Today : SessionGroupKey
    data object Yesterday : SessionGroupKey
    data object Last7Days : SessionGroupKey
    data object Last30Days : SessionGroupKey
    data class Month(val year: Int, val month: Int) : SessionGroupKey
}

data class SessionGroup(
    val key: SessionGroupKey,
    val sessions: List<Session>,
)

fun groupSessions(
    sessions: List<Session>,
    now: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<SessionGroup> {
    val (pinned, rest) = sessions.partition { it.pinned }

    val groups = mutableListOf<SessionGroup>()
    if (pinned.isNotEmpty()) {
        groups += SessionGroup(SessionGroupKey.Pinned, pinned)
    }

    val buckets = LinkedHashMap<SessionGroupKey, MutableList<Session>>()
    rest.forEach { session ->
        val date = Instant.ofEpochMilli(session.updatedAt).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, now)
        val key: SessionGroupKey = when {
            // 时钟回拨导致的「未来」时间也归到今天
            days <= 0L -> SessionGroupKey.Today
            days == 1L -> SessionGroupKey.Yesterday
            days <= 7L -> SessionGroupKey.Last7Days
            days <= 30L -> SessionGroupKey.Last30Days
            else -> SessionGroupKey.Month(date.year, date.monthValue)
        }
        buckets.getOrPut(key) { mutableListOf() }.add(session)
    }

    // 入参已按 updatedAt 倒序，月份的插入顺序即自然倒序
    buckets.forEach { (key, list) -> groups += SessionGroup(key, list) }
    return groups
}
