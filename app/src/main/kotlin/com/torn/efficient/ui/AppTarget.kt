package com.torn.efficient.ui

/** Intent extra carrying an internal app destination (stock alert deep links). */
const val APP_TARGET_EXTRA = "com.torn.efficient.extra.APP_TARGET"

/**
 * An in-app destination (as opposed to a Torn page opened in the in-app
 * browser). Pure Kotlin and total: unknown input returns `null`, so a stale
 * notification from an older build is ignored.
 */
sealed interface AppTarget {
    val key: String

    /** Opens the Market tab on a stock's detail screen. */
    data class StockDetail(val stockId: Int) : AppTarget {
        override val key: String get() = "stock:$stockId"
    }

    companion object {
        fun fromKey(raw: String?): AppTarget? {
            if (raw.isNullOrBlank()) return null
            val prefix = raw.substringBefore(':')
            val id = raw.substringAfter(':', missingDelimiterValue = "").toIntOrNull() ?: return null
            return when {
                prefix == "stock" && id > 0 -> StockDetail(id)
                else -> null
            }
        }
    }
}
