package com.sym.bookkeeping.data

/** 股性：人气票 / 小卡拉米。 */
enum class StockNature(val label: String) {
    Popular("人气票"),
    SmallFollower("小卡拉米");

    companion object {
        val labels: List<String> = entries.map { it.label }

        fun fromLabel(value: String?): StockNature? =
            entries.find { it.label == value?.trim() }
    }
}
