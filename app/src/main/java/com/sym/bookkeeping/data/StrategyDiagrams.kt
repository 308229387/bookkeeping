package com.sym.bookkeeping.data

data class StrategyDiagram(
    val id: String,
    val title: String,
    val subtitle: String,
    val assetPath: String,
    /** 关联战法 id，可空 */
    val relatedStrategyId: String? = null
)

object StrategyDiagramCatalog {
    val all: List<StrategyDiagram> = listOf(
        StrategyDiagram(
            id = "duanban_fanbao",
            title = "断板反包",
            subtitle = "中位调整后再启动，龙头/核心可半路，卡拉米打板确认",
            assetPath = "diagrams/duanban_fanbao.png",
            relatedStrategyId = "duanban_fanbao"
        )
    )

    fun forStrategy(strategyId: String): List<StrategyDiagram> =
        all.filter { it.relatedStrategyId == strategyId }

    fun findById(id: String): StrategyDiagram? = all.find { it.id == id }
}
