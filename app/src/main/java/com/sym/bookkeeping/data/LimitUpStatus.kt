package com.sym.bookkeeping.data

/**
 * 买入当天收盘是否封住涨停。
 * 涨停：当天收盘封住；炸板：摸过板但未收盘封住，或未涨停。
 */
enum class LimitUpStatus(val label: String) {
    Sealed("涨停"),
    Opened("炸板");

    companion object {
        val labels: List<String> = entries.map { it.label }

        fun fromLabel(value: String?): LimitUpStatus? =
            entries.find { it.label == value?.trim() }
    }
}
