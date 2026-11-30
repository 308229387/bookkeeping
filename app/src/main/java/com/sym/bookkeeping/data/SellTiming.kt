package com.sym.bookkeeping.data

/** 断板反包：买入当天的封板强弱。 */
enum class BuySeal(val label: String, val hint: String) {
    Strong(
        "强涨停",
        "三条都要满足：14:00前封住，封单占成交达到5%，开板回封不超过1次"
    ),
    Normal(
        "普通涨停",
        "收盘封住，但没到强，也没到弱。封单2%到不到5%，或者开板回封了2次，都还在这里"
    ),
    Weak(
        "弱涨停",
        "三条里占一条就是弱：封单占成交不到2%，或14:00后才封，或开板回封达到3次"
    ),
    Miss(
        "未涨停",
        "没封住，收盘仍接近涨停"
    ),
    MissDeep(
        "大幅回撤",
        "没封住，收盘离涨停较远"
    )
}

/** 第二天竞价相对昨收。 */
enum class NextOpen(val label: String, val hint: String) {
    LimitUp("涨停", "竞价在涨停价"),
    GapHigh("高开", "高开3%以上，不到涨停"),
    GapSmallHigh("小高开", "高开1%到3%"),
    Flat("平开", "昨收上下1%以内"),
    GapSmallLow("小低开", "低开1%到3%"),
    GapLow("低开", "低开3%以上，不到跌停"),
    LimitDown("跌停", "竞价在跌停价")
}

data class SellPlan(
    val watch: String,
    val sell: String,
    val extend: String
)

data class ClockRule(val name: String, val body: String)

object SellTiming {
    /**
     * 全部用分时最新价。等于昨收不算跌破，也不算站上。
     * 确认跌破是连续 60 秒，不是 3 分钟。3 分钟只用于冲过昨收和低开低走。
     */
    val clocks = listOf(
        ClockRule(
            "确认跌破昨收",
            "最新价第一次低于昨收开始计时。连续 60 秒每一笔都低于昨收，满 60 秒按当时价卖。这 60 秒里任一笔回到昨收或之上，计时作废，下次跌破重新计。不到 60 秒就拉回的，不卖。"
        ),
        ClockRule(
            "冲过昨收",
            "最新价第一次高于昨收开始计时。连续 180 秒每一笔都高于昨收，才算冲过。中间任一笔回到昨收或之下，计时作废。"
        ),
        ClockRule(
            "低开低走",
            "从 9:30:00 起算。9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。9:33 已经回到开盘价或之上，这条不卖。"
        ),
        ClockRule(
            "开板",
            "最新价到过涨停价之后又低于涨停价，当刻按当时价卖，不等 60 秒。"
        ),
        ClockRule(
            "跌停前",
            "最新价第一次 ≤ 跌停价 × 1.01，按当时价卖。不等成交落在跌停价。"
        ),
        ClockRule(
            "截止",
            "14:30:00 最新价仍低于昨收，按当时价卖。14:50:00 最新价仍低于涨停价，按当时价卖。"
        )
    )

    const val orderRule =
        "最新价还没到涨停价时，卖单挂在涨停价等，打到才成交。已经封在涨停价上再挂，会马上成交。要留到下一天，封住时不挂。"

    fun plan(buy: BuySeal, open: NextOpen): SellPlan = when (buy) {
        BuySeal.Strong -> strong(open)
        BuySeal.Normal -> normal(open)
        BuySeal.Weak -> weak(open)
        BuySeal.Miss -> missed(open, deep = false)
        BuySeal.MissDeep -> missed(open, deep = true)
    }

    private fun strong(open: NextOpen): SellPlan = when (open) {
        NextOpen.LimitUp -> SellPlan(
            watch = "看最新价有没有掉下涨停价。",
            sell = "先不挂卖单。开板当刻按当时价卖，不等 60 秒。",
            extend = "一直封死就留。第三天、第四天用新的一天重新对表。开板当刻卖，或最新价低于昨收连续满 60 秒再卖。"
        )
        NextOpen.GapHigh, NextOpen.GapSmallHigh, NextOpen.Flat -> SellPlan(
            watch = "看最新价能不能到涨停价。封住时不挂卖单。",
            sell = "开盘不卖。开板当刻卖。最新价低于昨收后连续满 60 秒，按当时价卖。14:30:00 最新价仍低于昨收，按当时价卖。14:50:00 最新价仍低于涨停价，按当时价卖。",
            extend = "收盘封死就留。第三天、第四天重新对表。哪天不再封死，哪天按表卖掉。"
        )
        NextOpen.GapSmallLow -> SellPlan(
            watch = "看到 9:33:00。先看最新价有没有回到昨收之上。",
            sell = "9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。拉回昨收上方之后，再跌破并连续满 60 秒，按当时价卖。封住时不挂单，开板当刻卖。",
            extend = "当天重新封死才留。第三天、第四天重新对表。"
        )
        NextOpen.GapLow -> SellPlan(
            watch = "看到 9:33:00，同时看最新价离跌停价还有多远。",
            sell = "9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。最新价第一次 ≤ 跌停价×1.01，按当时价卖。拉回昨收上方后，再跌破并连续满 60 秒，按当时价卖。",
            extend = "当天重新封死才留到第三天。没封死就不留。"
        )
        NextOpen.LimitDown -> SellPlan(
            watch = "跌停价上的卖单不会成交。看最新价能不能高于跌停价。",
            sell = "最新价一旦高于跌停价，按当时价卖。没有离开跌停价，不在跌停价上排队。",
            extend = "不留到第三天。"
        )
    }

    private fun normal(open: NextOpen): SellPlan = when (open) {
        NextOpen.LimitUp -> SellPlan(
            watch = "看最新价会不会掉下涨停价。",
            sell = "掉下涨停价的当刻，挂涨停价，马上成交。",
            extend = "一直不开板，留到第三天。第三天封成强涨停，才看第四天。第三天开板当刻卖。"
        )
        NextOpen.GapHigh, NextOpen.GapSmallHigh, NextOpen.Flat -> SellPlan(
            watch = "看最新价到涨停价后会不会掉下来。",
            sell = "开盘不卖。开板当刻卖。最新价低于昨收后连续满 60 秒，按当时价卖。14:30:00 最新价仍低于昨收，按当时价卖。14:50:00 最新价仍低于涨停价，按当时价卖。",
            extend = "收盘封死，留到第三天。第三天封成强涨停，才看第四天。否则第三天卖掉。"
        )
        NextOpen.GapSmallLow -> SellPlan(
            watch = "看到 9:33:00，看最新价有没有回到昨收之上。",
            sell = "拉回昨收上方后，再跌破并连续满 60 秒，按当时价卖。9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。开板当刻卖。",
            extend = "当天封死，只留第三天。第三天不是强涨停就卖。"
        )
        NextOpen.GapLow -> SellPlan(
            watch = "看到 9:33:00，同时看离跌停价还有多远。",
            sell = "9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。最新价第一次 ≤ 跌停价×1.01，按当时价卖。拉回昨收上方后，再跌破并连续满 60 秒，按当时价卖。",
            extend = "当天封死才留第三天。第三天不是强涨停就卖。"
        )
        NextOpen.LimitDown -> SellPlan(
            watch = "跌停价上的卖单不会成交。看最新价能不能高于跌停价。",
            sell = "最新价一旦高于跌停价，按当时价卖。没有离开跌停价，不在跌停价上排队。",
            extend = "不留到第三天。"
        )
    }

    private fun weak(open: NextOpen): SellPlan = when (open) {
        NextOpen.LimitUp -> SellPlan(
            watch = "看竞价是不是已经在涨停价。",
            sell = "挂涨停价，马上卖出。",
            extend = "不留。只有全天封成强涨停、还没卖掉，第三天才按强涨停对表。"
        )
        NextOpen.GapHigh, NextOpen.GapSmallHigh, NextOpen.Flat -> SellPlan(
            watch = "看最新价能不能打到涨停价。",
            sell = "开盘不卖。最新价还没到涨停价时，卖单挂在涨停价等，打到才成交。最新价低于昨收后连续满 60 秒，按当时价卖。14:30:00 最新价仍低于昨收，按当时价卖。14:50:00 最新价仍低于涨停价，按当时价卖。",
            extend = "当天不留。收盘封成强涨停，第三天再按强涨停对表。"
        )
        NextOpen.GapSmallLow, NextOpen.GapLow -> SellPlan(
            watch = "看到 9:33:00，看最新价有没有回到昨收之上。",
            sell = "9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。拉回昨收上方后，再跌破并连续满 60 秒，按当时价卖。卖单挂在涨停价等，打到才成交。",
            extend = "不留。收盘封成强涨停，第三天再对表。"
        )
        NextOpen.LimitDown -> SellPlan(
            watch = "跌停价上的卖单不会成交。看最新价能不能高于跌停价。",
            sell = "最新价一旦高于跌停价，按当时价卖。没有离开跌停价，不在跌停价上排队。",
            extend = "不留到第三天。"
        )
    }

    private fun missed(open: NextOpen, deep: Boolean): SellPlan = when (open) {
        NextOpen.LimitUp -> SellPlan(
            watch = "看竞价是不是在涨停价。",
            sell = "挂涨停价，马上卖出。",
            extend = if (deep) "不留到第三天。" else "不留。收盘若封成强涨停并且还在手里，第三天再对表。"
        )
        NextOpen.GapHigh, NextOpen.GapSmallHigh -> SellPlan(
            watch = "看最新价冲高后能不能连续 180 秒留在昨收上方。",
            sell = "开盘不卖。卖单挂在涨停价等，打到才成交。最新价低于昨收后连续满 60 秒，按当时价卖。14:50:00 最新价仍低于涨停价，按当时价卖。",
            extend = if (deep) "不留到第三天。" else "不留。收盘封成强涨停，第三天再对表。"
        )
        NextOpen.Flat, NextOpen.GapSmallLow -> SellPlan(
            watch = "看到 9:33:00，看最新价还在不在昨收下面。",
            sell = "9:33:00 最新价仍低于昨收，按当时价卖。9:33 之前已经回到昨收上方的，不因这条卖；之后再跌破，连续满 60 秒按当时价卖。卖单挂在涨停价等，打到才成交。",
            extend = if (deep) "不留到第三天。" else "不留。收盘封成强涨停，第三天再对表。"
        )
        NextOpen.GapLow -> SellPlan(
            watch = "看到 9:33:00，同时看离跌停价还有多远。",
            sell = "9:33:00 最新价仍低于开盘价，并且不高于 9:31:00 的最新价，按 9:33 的价格卖。最新价第一次 ≤ 跌停价×1.01，按当时价卖。拉回昨收上方后，再跌破并连续满 60 秒，按当时价卖。",
            extend = "不留到第三天。"
        )
        NextOpen.LimitDown -> SellPlan(
            watch = "跌停价上的卖单不会成交。看最新价能不能高于跌停价。",
            sell = "最新价一旦高于跌停价，按当时价卖。没有离开跌停价，不在跌停价上排队。",
            extend = "不留到第三天。"
        )
    }
}
