package com.example.platform

expect fun currentUptimeMillis(): Long

/** Pure-Kotlin thousands-separated integer formatter (e.g. 2500 -> "2,500") for all KMP targets. */
fun formatWithCommas(value: Int): String {
    val negative = value < 0
    val digits = if (negative) (-value.toLong()).toString() else value.toLong().toString()
    val out = StringBuilder(digits.length + digits.length / 3 + 1)
    if (negative) out.append('-')
    val firstGroup = digits.length % 3
    for (i in digits.indices) {
        if (i > 0 && (i - firstGroup) % 3 == 0) {
            out.append(',')
        }
        out.append(digits[i])
    }
    return out.toString()
}
