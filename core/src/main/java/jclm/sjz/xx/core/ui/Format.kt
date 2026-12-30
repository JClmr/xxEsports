package jclm.sjz.xx.core.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun money(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val abs = kotlin.math.abs(cents)
    val yuan = abs / 100
    val fen = abs % 100
    return if (fen == 0L) "$sign¥$yuan" else "$sign¥$yuan.${fen.toString().padStart(2, '0')}"
}

fun money(cents: Int): String = money(cents.toLong())

fun moneyPlain(cents: Long): String {
    val abs = kotlin.math.abs(cents)
    val yuan = abs / 100
    val fen = abs % 100
    return if (fen == 0L) yuan.toString() else "$yuan.${fen.toString().padStart(2, '0')}"
}

fun parseDateMillis(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mm:ss",
    )
    for (pattern in patterns) {
        try {
            val parser = SimpleDateFormat(pattern, Locale.US)
            parser.timeZone = TimeZone.getTimeZone("UTC")
            parser.isLenient = false
            return parser.parse(raw)?.time
        } catch (_: Exception) {
        }
    }
    return null
}

fun formatDateTime(raw: String?): String {
    val millis = parseDateMillis(raw) ?: return raw?.take(16)?.replace("T", " ") ?: ""
    val formatter = SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA)
    return formatter.format(Date(millis))
}

fun formatShortTime(raw: String?): String {
    val millis = parseDateMillis(raw) ?: return ""
    return SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(millis))
}

fun relativeTime(raw: String?): String {
    val millis = parseDateMillis(raw) ?: return ""
    val diff = System.currentTimeMillis() - millis
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000} 天前"
        else -> formatDateTime(raw)
    }
}

fun formatCountdown(remainingMillis: Long): String {
    if (remainingMillis <= 0) return "00:00"
    val totalSeconds = remainingMillis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val hours = minutes / 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes % 60, seconds) else "%02d:%02d".format(minutes, seconds)
}

fun typeLabel(type: String): String = when (type) {
    "TARGET_DELIVERY" -> "保底交付"; "COMPANION" -> "陪玩"; "ESCORT_RUN" -> "护航陪练"; else -> "定制服务"
}

fun statusTone(status: String): String = status
