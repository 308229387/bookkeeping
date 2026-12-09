package com.sym.bookkeeping.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sym.bookkeeping.data.market.DragonLeader

/** 某一交易日的龙头与热门股（最多 10 只）。同一天只留最后一次。 */
@Entity(tableName = "dragon_leader_days")
data class DragonLeaderDay(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 交易日，yyyyMMdd */
    val tradeDate: String,
    val leadersJson: String,
    val savedAt: Long
)

data class DragonLeaderDayRecord(
    val tradeDate: String,
    val savedAt: Long,
    val leaders: List<DragonLeader>
)

object DragonLeaderCodec {
    private val gson = Gson()
    private val listType = object : TypeToken<List<DragonLeader>>() {}.type

    fun encode(leaders: List<DragonLeader>): String = gson.toJson(leaders)

    fun decode(json: String): List<DragonLeader> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<DragonLeader>>(json, listType).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun toRecord(day: DragonLeaderDay): DragonLeaderDayRecord {
        return DragonLeaderDayRecord(
            tradeDate = day.tradeDate,
            savedAt = day.savedAt,
            leaders = decode(day.leadersJson)
        )
    }
}
