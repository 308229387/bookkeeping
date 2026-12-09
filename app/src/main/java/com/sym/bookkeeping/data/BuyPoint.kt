package com.sym.bookkeeping.data

/**
 * 买入方式：半路（涨停价之前上车）或涨停（摸板/封板/涨停价附近）。
 */
enum class BuyPoint(val label: String) {
    Halfway("半路"),
    LimitUp("涨停");

    companion object {
        val labels: List<String> = entries.map { it.label }

        fun fromLabel(value: String?): BuyPoint? {
            val trimmed = value?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            // 旧标签「打板」并入「涨停」
            if (trimmed == "打板") return LimitUp
            return entries.find { it.label == trimmed }
        }
    }
}
