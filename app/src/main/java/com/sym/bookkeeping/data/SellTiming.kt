package com.sym.bookkeeping.data

/** 持仓标的角色：核心人气票 vs 小卡拉米。 */
enum class StockRole(val label: String, val hint: String) {
    CorePopular(
        "核心人气票",
        "主线辨识度、能带板块的前排票：人气/成交额前排、板块龙或公认核心。"
    ),
    SmallFollower(
        "小卡拉米",
        "跟风、后排、辨识度弱：蹭题材、后排加速、纯情绪杂毛，都归这里。"
    )
}

/**
 * 买入当日收盘形态。
 * 核心人气票用「涨停或收红 / 收阴」；小卡拉米用「涨停 / 未涨停」。
 */
enum class BuyDayClose(val label: String, val hint: String) {
    LimitOrRed(
        "涨停或收红",
        "收盘封住涨停，或收盘价 ≥ 昨收。核心人气票用这一档。"
    ),
    Yin(
        "收阴",
        "收盘价 < 昨收（买日收绿）。既没涨停、收盘又弱于昨收，核心人气票用这一档。"
    ),
    LimitUp(
        "涨停",
        "收盘封住涨停。小卡拉米只有封住才走「持有观察」两条。"
    ),
    NotLimitUp(
        "未涨停",
        "收盘没封住：炸板、摸板回落、收红未封、收阴，一律算未涨停。"
    )
}

data class SellPlan(
    val title: String,
    val watch: String,
    val sell: String,
    val note: String
)

data class ClockRule(val name: String, val body: String)

object SellTiming {

    val premise = listOf(
        "A 股 T+1：买入当天不能卖，下面所有卖点都从次日开始算。",
        "先定角色（核心人气票 / 小卡拉米），再看买入当日收盘，对到唯一一张表。",
        "只有「可持有观察」的档位才用两条卖点；其余一律次日开盘清。"
    )

    /** 操作口径，替代旧的 60 秒 / 低开低走等时钟。 */
    val clocks = listOf(
        ClockRule(
            "触及跌停",
            "次日及以后，最新价第一次 ≤ 跌停价就卖，挂涨停价或市价撮合，不等跌停板上排队。触及即走，不赌回封。"
        ),
        ClockRule(
            "收盘低于昨收",
            "次日及以后，14:50 最新价仍低于昨收，按当时价卖。不必等正式收盘；等于昨收不算破。当天没破昨收、也没触及跌停，可以留到下一天，下一天重新对这两条。"
        ),
        ClockRule(
            "次日开盘卖出",
            "集合竞价就挂卖，或 9:30 开盘后立刻按现价清掉。竞价已在跌停：不在跌停价排队，最新价一离开跌停价立刻卖。"
        )
    )

    const val orderRule =
        "可持有观察时：盘中优先防跌停，尾盘再看昨收。两条都没触发才隔夜。开盘必卖档：不留、不看盘中修复。"

    /** 某角色下，买入当日可选的收盘档。 */
    fun closesFor(role: StockRole): List<BuyDayClose> = when (role) {
        StockRole.CorePopular -> listOf(BuyDayClose.LimitOrRed, BuyDayClose.Yin)
        StockRole.SmallFollower -> listOf(BuyDayClose.LimitUp, BuyDayClose.NotLimitUp)
    }

    fun plan(role: StockRole, close: BuyDayClose): SellPlan = when (role) {
        StockRole.CorePopular -> when (close) {
            BuyDayClose.LimitOrRed, BuyDayClose.LimitUp -> holdObserve(
                title = "核心人气票 · 买入当日涨停或收红",
                why = "买日够强，次日开始用两条硬规则管退出，不按开盘高低临时改口。"
            )
            BuyDayClose.Yin, BuyDayClose.NotLimitUp -> openDump(
                title = "核心人气票 · 买入当日收阴",
                why = "买日已经走弱，资格只到隔夜；次日开盘清，不看修复。"
            )
        }
        StockRole.SmallFollower -> when (close) {
            BuyDayClose.LimitUp, BuyDayClose.LimitOrRed -> holdObserve(
                title = "小卡拉米 · 买入当日涨停",
                why = "跟风票只有封住涨停才给观察资格；卖点与核心人气票相同，更不容忍拖泥带水。"
            )
            BuyDayClose.NotLimitUp, BuyDayClose.Yin -> openDump(
                title = "小卡拉米 · 买入当日未涨停",
                why = "没封住就没有持有观察资格；次日开盘清。"
            )
        }
    }

    private fun holdObserve(title: String, why: String) = SellPlan(
        title = title,
        watch = "次日起盯两件事：有没有砸到跌停价；尾盘还在不在昨收上方。",
        sell = "① 盘中触及跌停，直接卖出。② 收盘（按 14:50 口径）低于昨收，卖掉。两条都没碰到，可以继续拿，每天重新对这两条。",
        note = why
    )

    private fun openDump(title: String, why: String) = SellPlan(
        title = title,
        watch = "只看次日开盘窗口，不看盘中能否翻红或回封。",
        sell = "次日开盘卖出。竞价跌停则打开后立刻卖，不在跌停价排队。",
        note = why
    )

    /** 四条总表，方便一页扫完。 */
    val summaryRows = listOf(
        "核心人气票 · 涨停或收红 → 触及跌停卖 / 收盘低于昨收卖",
        "核心人气票 · 收阴 → 次日开盘卖出",
        "小卡拉米 · 涨停 → 触及跌停卖 / 收盘低于昨收卖",
        "小卡拉米 · 未涨停 → 次日开盘卖出"
    )
}
