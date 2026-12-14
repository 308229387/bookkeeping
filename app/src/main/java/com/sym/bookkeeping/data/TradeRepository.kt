package com.sym.bookkeeping.data

import com.sym.bookkeeping.data.market.DragonLeader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TradeRepository(
    private val dao: TradeDao,
    private val reviewLogDao: ReviewLogDao,
    private val trackLogDao: TrackLogDao,
    private val lessonLogDao: LessonLogDao,
    private val dragonLeaderDayDao: DragonLeaderDayDao
) {
    fun observeAll(): Flow<List<TradeRecord>> = dao.observeAll()

    fun observeById(id: Long): Flow<TradeRecord?> = dao.observeById(id)

    fun observeWithJournal(): Flow<List<TradeRecord>> = dao.observeWithJournal()

    fun observeMethods(): Flow<List<String>> = dao.observeMethods()

    fun observeReviewLogs(): Flow<List<ReviewLog>> = reviewLogDao.observeAll()

    fun observeReviewById(id: Long): Flow<ReviewLog?> = reviewLogDao.observeById(id)

    fun observeTrackLogs(): Flow<List<TrackLog>> = trackLogDao.observeAll()

    fun observeTrackById(id: Long): Flow<TrackLog?> = trackLogDao.observeById(id)

    fun observeLessonLogs(): Flow<List<LessonLog>> = lessonLogDao.observeAll()

    fun observeDragonLeaderDays(): Flow<List<DragonLeaderDayRecord>> =
        dragonLeaderDayDao.observeAll().map { days -> days.map(DragonLeaderCodec::toRecord) }

    fun observeLessonById(id: Long): Flow<LessonLog?> = lessonLogDao.observeById(id)

    suspend fun getAll(): List<TradeRecord> = dao.getAll()

    suspend fun getAllReviews(): List<ReviewLog> = reviewLogDao.getAll()

    suspend fun getAllTracks(): List<TrackLog> = trackLogDao.getAll()

    suspend fun getAllLessons(): List<LessonLog> = lessonLogDao.getAll()

    suspend fun trackCount(): Int = trackLogDao.count()

    suspend fun getById(id: Long): TradeRecord? = dao.getById(id)

    suspend fun getReviewById(id: Long): ReviewLog? = reviewLogDao.getById(id)

    suspend fun getTrackById(id: Long): TrackLog? = trackLogDao.getById(id)

    suspend fun getLessonById(id: Long): LessonLog? = lessonLogDao.getById(id)

    suspend fun save(record: TradeRecord): Long {
        val now = System.currentTimeMillis()
        return if (record.id == 0L) {
            dao.insert(record.copy(createdAt = now, updatedAt = now))
        } else {
            dao.update(record.copy(updatedAt = now))
            record.id
        }
    }

    suspend fun saveDragonLeaderDay(tradeDate: String, leaders: List<DragonLeader>) {
        if (tradeDate.length != 8 || leaders.isEmpty()) return
        val now = System.currentTimeMillis()
        val existing = dragonLeaderDayDao.getByDate(tradeDate)
        val json = DragonLeaderCodec.encode(leaders)
        if (existing == null) {
            dragonLeaderDayDao.insert(
                DragonLeaderDay(tradeDate = tradeDate, leadersJson = json, savedAt = now)
            )
        } else {
            dragonLeaderDayDao.update(existing.copy(leadersJson = json, savedAt = now))
        }
    }

    suspend fun saveReview(log: ReviewLog): Long {
        val now = System.currentTimeMillis()
        return if (log.id == 0L) {
            reviewLogDao.insert(log.copy(createdAt = now, updatedAt = now))
        } else {
            reviewLogDao.update(log.copy(updatedAt = now))
            log.id
        }
    }

    suspend fun saveLesson(log: LessonLog): Long {
        val now = System.currentTimeMillis()
        return if (log.id == 0L) {
            lessonLogDao.insert(log.copy(createdAt = now, updatedAt = now))
        } else {
            lessonLogDao.update(log.copy(updatedAt = now))
            log.id
        }
    }

    suspend fun saveTrack(log: TrackLog): Long {
        val now = System.currentTimeMillis()
        return if (log.id == 0L) {
            trackLogDao.insert(log.copy(createdAt = now, updatedAt = now))
        } else {
            trackLogDao.update(log.copy(updatedAt = now))
            log.id
        }
    }

    suspend fun delete(record: TradeRecord) = dao.delete(record)

    suspend fun deleteReview(log: ReviewLog) = reviewLogDao.delete(log)

    suspend fun deleteTrack(log: TrackLog) = trackLogDao.delete(log)

    suspend fun deleteLesson(log: LessonLog) = lessonLogDao.delete(log)

    suspend fun replaceAll(records: List<TradeRecord>) {
        dao.deleteAll()
        if (records.isNotEmpty()) {
            dao.insertAll(records.map { it.copy(id = 0) })
        }
    }

    suspend fun mergeImport(records: List<TradeRecord>) {
        if (records.isNotEmpty()) {
            dao.insertAll(records.map { it.copy(id = 0) })
        }
    }

    suspend fun replaceAllReviews(logs: List<ReviewLog>) {
        reviewLogDao.deleteAll()
        if (logs.isNotEmpty()) {
            reviewLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun mergeReviews(logs: List<ReviewLog>) {
        if (logs.isNotEmpty()) {
            reviewLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun replaceAllTracks(logs: List<TrackLog>) {
        trackLogDao.deleteAll()
        if (logs.isNotEmpty()) {
            trackLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun mergeTracks(logs: List<TrackLog>) {
        if (logs.isNotEmpty()) {
            trackLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun replaceAllLessons(logs: List<LessonLog>) {
        lessonLogDao.deleteAll()
        if (logs.isNotEmpty()) {
            lessonLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun mergeLessons(logs: List<LessonLog>) {
        if (logs.isNotEmpty()) {
            lessonLogDao.insertAll(logs.map { it.copy(id = 0) })
        }
    }

    suspend fun replaceFullBackup(
        records: List<TradeRecord>,
        reviews: List<ReviewLog>,
        tracks: List<TrackLog> = emptyList(),
        lessons: List<LessonLog> = emptyList()
    ) {
        replaceAll(records)
        replaceAllReviews(reviews)
        replaceAllTracks(tracks)
        replaceAllLessons(lessons)
    }

    suspend fun mergeFullBackup(
        records: List<TradeRecord>,
        reviews: List<ReviewLog>,
        tracks: List<TrackLog> = emptyList(),
        lessons: List<LessonLog> = emptyList()
    ) {
        mergeImport(records)
        mergeReviews(reviews)
        mergeTracks(tracks)
        mergeLessons(lessons)
    }

    /** 首次写入推荐观察池（仅当跟踪表为空） */
    suspend fun seedRecommendTracksIfEmpty() {
        if (trackLogDao.count() > 0) return
        val now = System.currentTimeMillis()
        val method = "趋势回踩·硬止损法"
        val seeds = listOf(
            TrackLog(
                symbol = "招商银行",
                method = method,
                status = "观察中",
                content = """【推荐跟踪·未成交】
代码参考：600036
手法：趋势回踩·硬止损法（3～10日快验证）
理由：活跃中军、波动适中，适合短周期验证；勿用茅台类慢牛。

【观察要点】
1. 收盘 > MA20 且 MA20 未下行
2. 近 3 日回踩 MA10 后站回
3. 距 MA10 ≤ 3%，不追高
4. 触发买点后再记入「记录」；本条只跟踪推荐。

【卖点纪律】破 MA10 / -4% 硬止损 / +6%～+12% / 满 10 日清仓
""".trim(),
                trackDate = now,
                createdAt = now,
                updatedAt = now
            ),
            TrackLog(
                symbol = "中国平安",
                method = method,
                status = "观察中",
                content = """【推荐跟踪·未成交】
代码参考：601318
手法：趋势回踩·硬止损法（3～10日快验证）
理由：流动性好、趋势信号清晰，便于 10～15 笔快速统计期望。

【观察要点】
同招行规则；未满足买点只观察，不提前记入交易记录。

【卖点纪律】破 MA10 / -4% 硬止损 / +6%～+12% / 满 10 日清仓
""".trim(),
                trackDate = now,
                createdAt = now,
                updatedAt = now
            ),
            TrackLog(
                symbol = "海康威视",
                method = method,
                status = "观察中",
                content = """【推荐跟踪·未成交】
代码参考：002415
手法：趋势回踩·硬止损法（3～10日快验证）
理由：科技中军、日波动够用，比超大票更适合 3～10 日验证周期。

【观察要点】
MA20 多头 + 回踩站回 MA10 才考虑出手；出手后到「记录」记账，此处继续可写每日跟踪。

【卖点纪律】破 MA10 / -4% 硬止损 / +6%～+12% / 满 10 日清仓
""".trim(),
                trackDate = now,
                createdAt = now,
                updatedAt = now
            )
        )
        trackLogDao.insertAll(seeds)
    }

    /** 标题还没有时写入条件单这篇。是否只写一次由调用方记。 */
    suspend fun seedConditionLessonIfNeeded() {
        if (lessonLogDao.countByTitle(CONDITION_LESSON_TITLE) > 0) return
        val now = CONDITION_LESSON_DATE
        lessonLogDao.insert(
            LessonLog(
                title = CONDITION_LESSON_TITLE,
                content = CONDITION_LESSON_BODY,
                imagePath = CONDITION_LESSON_IMAGE,
                lessonDate = now,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /** 九阳这篇（带日K）。是否只写一次由调用方记。 */
    suspend fun seedJiuyangLessonIfNeeded() {
        if (lessonLogDao.countByTitle(JIUYANG_LESSON_TITLE) > 0) return
        // 纠正误写成「反K线」的旧标题
        lessonLogDao.deleteByTitle(JIUYANG_LESSON_OLD_TITLE)
        val now = JIUYANG_LESSON_DATE
        lessonLogDao.insert(
            LessonLog(
                title = JIUYANG_LESSON_TITLE,
                content = JIUYANG_LESSON_BODY,
                imagePath = JIUYANG_LESSON_IMAGE,
                lessonDate = now,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    companion object {
        const val CONDITION_LESSON_TITLE = "创源股份条件单忘撤"
        const val CONDITION_LESSON_IMAGE = "lesson_charts/20261130_condition.jpg"
        const val CONDITION_LESSON_DATE = 1796018460000L
        val CONDITION_LESSON_BODY = """
            创源股份 300703。

            1. 加条件单的，必须得在自选中。
            2. 观察如果均线没上来，要及时撤掉。
            3. 下午还不涨停，也要撤条件单。不然忘了，后排冲板爆头，亏损严重。
        """.trimIndent()

        const val JIUYANG_LESSON_OLD_TITLE = "九阳股份反K线节奏"
        const val JIUYANG_LESSON_TITLE = "九阳股份大亏：节奏与盈亏比"
        const val JIUYANG_LESSON_IMAGE = "lesson_charts/20261201_jiuyang_fank.jpg"
        const val JIUYANG_LESSON_DATE = 1796108400000L
        val JIUYANG_LESSON_BODY = """
            九阳股份 002242。11月30日板买入，12月1日跌停开出，去税费约 −10%。日K附在上面。

            1. 要注意节奏。高度堆到后期，再上一板空间往往不够。
            2. 后期盈亏比不太合适的时候，别太轻易上：亏起来容易是一个板，赚的却只剩半截。
            3. 这次大亏记成节奏错了，对照日K看位置，不要只盯着当日板好看。
        """.trimIndent()
    }
}
