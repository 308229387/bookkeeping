package com.sym.bookkeeping.ui

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sym.bookkeeping.BookkeepingApp
import com.sym.bookkeeping.data.BuyPoint
import com.sym.bookkeeping.data.DragonLeaderDayRecord
import com.sym.bookkeeping.data.AnalysisCalculator
import com.sym.bookkeeping.data.ImportExportHelper
import com.sym.bookkeeping.data.LessonLog
import com.sym.bookkeeping.data.MethodStats
import com.sym.bookkeeping.data.ReviewLog
import com.sym.bookkeeping.data.StrategyCatalog
import com.sym.bookkeeping.data.TrackLog
import com.sym.bookkeeping.data.TradeRecord
import com.sym.bookkeeping.data.TradeRepository
import com.sym.bookkeeping.data.UserStrategyStore
import com.sym.bookkeeping.data.market.LimitFocusCache
import com.sym.bookkeeping.data.market.LimitFocusResult
import com.sym.bookkeeping.data.market.LimitSectionReady
import com.sym.bookkeeping.data.market.LimitUpCount
import com.sym.bookkeeping.data.market.LimitUpPoolResult
import com.sym.bookkeeping.data.market.LimitUpUiState
import com.sym.bookkeeping.data.market.ThsLimitUpApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TradeSort(val label: String) {
    DateDesc("最新"),
    RatioDesc("盈亏比↓"),
    RatioAsc("盈亏比↑"),
    ProfitDesc("金额↓"),
    ProfitAsc("金额↑")
}

/** 交易日 0 点。同一天里的时分不参与同花顺顺序。 */
private fun tradeDayStart(millis: Long): Long {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = millis
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}

/** 同花顺已清仓同一天内按股票代码从小到大。 */
private fun tonghuashunCode(symbol: String): String {
    val tail = symbol.takeLast(6)
    return if (tail.length == 6 && tail.all { it.isDigit() }) tail else symbol
}

/** 按交易日相对今天回溯。全部表示不限时间。 */
enum class TradeTimeRange(val label: String) {
    Month1("1月内"),
    Month3("3月内"),
    HalfYear("半年"),
    Year1("1年"),
    All("全部");

    fun startMillis(now: Long = System.currentTimeMillis()): Long? {
        if (this == All) return null
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = now
        when (this) {
            Month1 -> calendar.add(Calendar.MONTH, -1)
            Month3 -> calendar.add(Calendar.MONTH, -3)
            HalfYear -> calendar.add(Calendar.MONTH, -6)
            Year1 -> calendar.add(Calendar.YEAR, -1)
            All -> return null
        }
        return calendar.timeInMillis
    }
}

data class TradeListUiState(
    val records: List<TradeRecord> = emptyList(),
    val query: String = "",
    val selectedMethod: String? = null,
    val methods: List<String> = emptyList(),
    val selectedLimitUpStatus: String? = null,
    val selectedBuyPoint: String? = null,
    val selectedStockNature: String? = null,
    val sort: TradeSort = TradeSort.DateDesc,
    val timeRange: TradeTimeRange = TradeTimeRange.All
) {
    /** 当前手法/涨停状态/买点/股性/搜索/时间筛选后的集合（未排序） */
    val matched: List<TradeRecord>
        get() {
            val since = timeRange.startMillis()
            return records.filter { record ->
                val matchMethod = selectedMethod == null || record.method == selectedMethod
                val matchLimit = selectedLimitUpStatus == null ||
                    record.limitUpStatus == selectedLimitUpStatus
                val matchBuyPoint = selectedBuyPoint == null ||
                    record.buyPoint == selectedBuyPoint
                val matchNature = selectedStockNature == null ||
                    record.stockNature == selectedStockNature
                val matchTime = since == null || record.tradeDate >= since
                val q = query.trim()
                val matchQuery = q.isEmpty() ||
                    record.symbol.contains(q, ignoreCase = true) ||
                    record.method.contains(q, ignoreCase = true) ||
                    record.limitUpStatus.contains(q, ignoreCase = true) ||
                    record.buyPoint.contains(q, ignoreCase = true) ||
                    record.stockNature.contains(q, ignoreCase = true) ||
                    record.journal.contains(q, ignoreCase = true)
                matchMethod && matchLimit && matchBuyPoint && matchNature && matchTime && matchQuery
            }
        }

    /** 顶部汇总：按当前筛选范围统计 */
    val summary: MethodStats
        get() = AnalysisCalculator.overall(matched)

    val filtered: List<TradeRecord>
        get() {
            val list = matched
            return when (sort) {
                TradeSort.DateDesc -> list.sortedWith(
                    compareByDescending<TradeRecord> { tradeDayStart(it.tradeDate) }
                        .thenBy { tonghuashunCode(it.symbol) }
                        .thenBy { it.id }
                )
                TradeSort.RatioDesc -> list.sortedByDescending { it.riskRewardRatio }
                TradeSort.RatioAsc -> list.sortedBy { it.riskRewardRatio }
                TradeSort.ProfitDesc -> list.sortedByDescending { it.profit }
                TradeSort.ProfitAsc -> list.sortedBy { it.profit }
            }
        }
}

data class AnalysisUiState(
    val overall: MethodStats = MethodStats(
        method = "全部",
        totalCount = 0,
        winCount = 0,
        lossCount = 0,
        breakEvenCount = 0,
        totalProfit = 0.0,
        avgProfit = 0.0,
        avgRiskRewardRatio = 0.0,
        totalRiskRewardRatio = 0.0
    ),
    val byMethod: List<MethodStats> = emptyList()
)

sealed interface UiMessage {
    data class Text(val value: String) : UiMessage
}

class TradeViewModel(
    application: Application,
    private val repository: TradeRepository,
    private val importExportHelper: ImportExportHelper,
    private val thsLimitUpApi: ThsLimitUpApi = ThsLimitUpApi()
) : AndroidViewModel(application) {

    private val listPrefs = application.getSharedPreferences(LIST_PREFS, Context.MODE_PRIVATE)

    private val query = MutableStateFlow("")
    private val selectedMethod = MutableStateFlow(readSavedMethod())
    private val selectedLimitUpStatus = MutableStateFlow(readSavedLimitUpStatus())
    private val selectedBuyPoint = MutableStateFlow(readSavedBuyPoint())
    private val selectedStockNature = MutableStateFlow(readSavedStockNature())
    private val sort = MutableStateFlow(readSavedSort())
    private val timeRange = MutableStateFlow(readSavedTimeRange())

    private val _limitUpState = MutableStateFlow(LimitUpUiState())
    val limitUpState: StateFlow<LimitUpUiState> = _limitUpState.asStateFlow()
    private var limitUpGeneration = 0

    private data class ListFilters(
        val method: String?,
        val board: String?,
        val buy: String?,
        val nature: String?
    )

    val listState: StateFlow<TradeListUiState> = combine(
        repository.observeAll(),
        repository.observeMethods(),
        query,
        combine(
            selectedMethod,
            selectedLimitUpStatus,
            selectedBuyPoint,
            selectedStockNature
        ) { method, board, buy, nature ->
            ListFilters(method, board, buy, nature)
        },
        combine(sort, timeRange) { sortMode, range -> sortMode to range }
    ) { records, methods, q, filters, sortAndTime ->
        val (sortMode, range) = sortAndTime
        val trades = records.filter {
            it.method != "盘面复盘" && it.symbol != "A股盘面"
        }
        TradeListUiState(
            records = trades,
            query = q,
            selectedMethod = filters.method,
            methods = methods.filter { it != "盘面复盘" },
            selectedLimitUpStatus = filters.board,
            selectedBuyPoint = filters.buy,
            selectedStockNature = filters.nature,
            sort = sortMode,
            timeRange = range
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TradeListUiState())

    val trackLogs: StateFlow<List<TrackLog>> = repository.observeTrackLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reviewLogs: StateFlow<List<ReviewLog>> = repository.observeReviewLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lessonLogs: StateFlow<List<LessonLog>> = repository.observeLessonLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dragonLeaderDays: StateFlow<List<DragonLeaderDayRecord>> =
        repository.observeDragonLeaderDays()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editingTrack = MutableStateFlow(TrackLog())
    val editingTrack: StateFlow<TrackLog> = _editingTrack.asStateFlow()

    private val _editingReview = MutableStateFlow(ReviewLog())
    val editingReview: StateFlow<ReviewLog> = _editingReview.asStateFlow()

    private val _editingLesson = MutableStateFlow(LessonLog())
    val editingLesson: StateFlow<LessonLog> = _editingLesson.asStateFlow()

    val analysisState: StateFlow<AnalysisUiState> = repository.observeAll()
        .map { records ->
            val trades = records.filter {
                it.method != "盘面复盘" && it.symbol != "A股盘面"
            }
            AnalysisUiState(
                overall = AnalysisCalculator.overall(trades),
                byMethod = AnalysisCalculator.byMethod(trades)
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalysisUiState())

    private val _messages = MutableSharedFlow<UiMessage>()
    val messages = _messages.asSharedFlow()

    private val _editing = MutableStateFlow(TradeRecord())
    val editing: StateFlow<TradeRecord> = _editing.asStateFlow()

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSelectedMethod(method: String?) {
        selectedMethod.value = method
        listPrefs.edit().putString(KEY_METHOD, method.orEmpty()).apply()
    }

    fun setSelectedLimitUpStatus(status: String?) {
        selectedLimitUpStatus.value = status
        listPrefs.edit().putString(KEY_LIMIT_UP, status.orEmpty()).apply()
    }

    fun setSelectedBuyPoint(point: String?) {
        selectedBuyPoint.value = point
        listPrefs.edit().putString(KEY_BUY_POINT, point.orEmpty()).apply()
    }

    fun setSelectedStockNature(nature: String?) {
        selectedStockNature.value = nature
        listPrefs.edit().putString(KEY_STOCK_NATURE, nature.orEmpty()).apply()
    }

    fun setSort(value: TradeSort) {
        sort.value = value
        listPrefs.edit().putString(KEY_SORT, value.name).apply()
    }

    fun setTimeRange(value: TradeTimeRange) {
        timeRange.value = value
        listPrefs.edit().putString(KEY_TIME, value.name).apply()
    }

    private fun readSavedMethod(): String? =
        listPrefs.getString(KEY_METHOD, null)?.takeIf { it.isNotEmpty() }

    private fun readSavedLimitUpStatus(): String? =
        listPrefs.getString(KEY_LIMIT_UP, null)?.takeIf { it.isNotEmpty() }

    private fun readSavedBuyPoint(): String? {
        val raw = listPrefs.getString(KEY_BUY_POINT, null)?.takeIf { it.isNotEmpty() } ?: return null
        // 旧筛选项「打板」并入「涨停」
        return if (raw == "打板") BuyPoint.LimitUp.label else raw
    }

    private fun readSavedStockNature(): String? =
        listPrefs.getString(KEY_STOCK_NATURE, null)?.takeIf { it.isNotEmpty() }

    private fun readSavedSort(): TradeSort =
        listPrefs.getString(KEY_SORT, null)
            ?.let { name -> TradeSort.entries.find { it.name == name } }
            ?: TradeSort.DateDesc

    private fun readSavedTimeRange(): TradeTimeRange =
        listPrefs.getString(KEY_TIME, null)
            ?.let { name -> TradeTimeRange.entries.find { it.name == name } }
            ?: TradeTimeRange.All

    fun startCreate() {
        _editing.value = TradeRecord()
    }

    fun loadForEdit(id: Long) {
        viewModelScope.launch {
            val record = repository.getById(id)
            if (record != null) {
                _editing.value = record
            } else {
                _editing.value = TradeRecord()
                _messages.emit(UiMessage.Text("未找到该记录"))
            }
        }
    }

    fun updateEditing(transform: (TradeRecord) -> TradeRecord) {
        _editing.update(transform)
    }

    fun saveEditing(onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val record = _editing.value
            if (record.method.isBlank() && record.symbol.isBlank()) {
                _messages.emit(UiMessage.Text("请至少填写标的或手法"))
                return@launch
            }
            val id = repository.save(record)
            _messages.emit(UiMessage.Text("已保存"))
            onSaved(id)
        }
    }

    fun delete(record: TradeRecord) {
        viewModelScope.launch {
            repository.delete(record)
            _messages.emit(UiMessage.Text("已删除"))
        }
    }

    fun saveReviewLog(title: String, content: String, reviewDate: Long, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveReview(
                ReviewLog(
                    title = title,
                    content = content,
                    reviewDate = reviewDate
                )
            )
            _messages.emit(UiMessage.Text("复盘日志已保存"))
            onSaved(id)
        }
    }

    /**
     * 打开行情：已有数据或磁盘缓存先留在页面上，再拉新数据。
     * 没有缓存时仍按块逐步显示。成功后写入缓存。
     */
    fun refreshLimitUpPool() {
        val generation = ++limitUpGeneration
        viewModelScope.launch {
            if (_limitUpState.value.focus == null) {
                val snap = withContext(Dispatchers.IO) {
                    LimitFocusCache.load(getApplication())
                }
                if (generation != limitUpGeneration) return@launch
                if (snap != null && _limitUpState.value.focus == null) {
                    _limitUpState.value = limitUpStateFrom(
                        focus = snap.focus,
                        ready = snap.sectionReady,
                        updatedAt = snap.updatedAt,
                        loading = true
                    )
                }
            }
            if (generation != limitUpGeneration) return@launch
            val keepVisible = _limitUpState.value.focus
            _limitUpState.update { it.copy(loading = true, error = null) }
            var latest: LimitFocusResult? = null
            var latestReady = LimitSectionReady()
            try {
                thsLimitUpApi.fetchLimitFocusProgressive(historyDays = 20) { focus, ready ->
                    if (generation != limitUpGeneration) return@fetchLimitFocusProgressive
                    latest = focus
                    latestReady = ready
                    if (keepVisible == null) {
                        _limitUpState.value = limitUpStateFrom(
                            focus = focus,
                            ready = ready,
                            updatedAt = System.currentTimeMillis(),
                            loading = !ready.allReady
                        )
                    }
                }
                if (generation != limitUpGeneration) return@launch
                val fresh = latest
                if (fresh != null) {
                    val updatedAt = System.currentTimeMillis()
                    _limitUpState.value = limitUpStateFrom(
                        focus = fresh,
                        ready = latestReady,
                        updatedAt = updatedAt,
                        loading = false
                    )
                    withContext(Dispatchers.IO) {
                        LimitFocusCache.save(
                            getApplication(),
                            LimitFocusCache.Snapshot(
                                updatedAt = updatedAt,
                                focus = fresh,
                                sectionReady = latestReady
                            )
                        )
                        if (latestReady.leaders && fresh.leaders.isNotEmpty()) {
                            repository.saveDragonLeaderDay(fresh.date, fresh.leaders)
                        }
                    }
                } else {
                    _limitUpState.update { it.copy(loading = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation != limitUpGeneration) return@launch
                _limitUpState.update {
                    it.copy(
                        loading = false,
                        error = if (it.focus == null) e.message ?: "拉取涨停聚焦失败" else null
                    )
                }
                _messages.emit(UiMessage.Text("涨停聚焦拉取失败：${e.message}"))
            }
        }
    }

    private fun limitUpStateFrom(
        focus: LimitFocusResult,
        ready: LimitSectionReady,
        updatedAt: Long,
        loading: Boolean
    ): LimitUpUiState {
        return LimitUpUiState(
            loading = loading,
            error = null,
            result = LimitUpPoolResult(
                date = focus.date,
                total = focus.upStocks.size,
                count = LimitUpCount(
                    todayNum = focus.upCount.num,
                    todayHistoryNum = focus.upCount.historyNum,
                    todayRate = focus.upCount.rate,
                    todayOpenNum = focus.upCount.openNum,
                    yesterdayNum = focus.yesterdayUpNum
                ),
                stocks = focus.upStocks
            ),
            focus = focus,
            sectionReady = ready,
            updatedAt = updatedAt
        )
    }

    /** 把当前涨停聚焦摘要写入一条复盘日志 */
    fun saveLimitUpSnapshotToReview(onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val focus = _limitUpState.value.focus
            if (focus == null) {
                _messages.emit(UiMessage.Text("请先刷新涨停页"))
                return@launch
            }
            val body = buildString {
                appendLine("日期 ${focus.date} ${focus.tradeStatus}")
                append("涨停 ").append(focus.upCount.num)
                append("（昨 ").append(focus.yesterdayUpNum).append("）")
                append(" 封板率 ").append(String.format("%.1f%%", focus.upCount.rate * 100))
                append(" 开板 ").append(focus.upCount.openNum)
                appendLine()
                append("跌停 ").append(focus.downCount.num)
                append("（昨 ").append(focus.yesterdayDownNum).append("）")
                appendLine()
                appendLine()
                appendLine("【连板天梯】")
                if (focus.ladder.isEmpty()) {
                    appendLine("暂无连板")
                } else {
                    focus.ladder.forEach { level ->
                        append(level.height).append("板：")
                        append(level.stocks.joinToString("、") { it.name.ifBlank { it.code } })
                        appendLine()
                    }
                }
                appendLine()
                appendLine("【涨跌家数】涨 ${focus.todayRise} 跌 ${focus.todayFall} 平 ${focus.todayFlat}")
                focus.breadthDays.forEach { d ->
                    append(d.date).append(" 涨").append(d.rise)
                    append(" 跌").append(d.fall).append(" 平").append(d.flat)
                    appendLine()
                }
                appendLine()
                appendLine("【近二十日涨跌停】")
                focus.recentDays.forEach { d ->
                    append(d.date).append(" 涨停").append(d.up.num)
                    append(" 跌停").append(d.down.num)
                    append(" 封板").append(String.format("%.0f%%", d.up.rate * 100))
                    appendLine()
                }
                appendLine()
                appendLine("【涨停池】")
                focus.upStocks.take(30).forEach { s ->
                    append(s.code).append(' ').append(s.name)
                    if (s.highDays.isNotBlank()) append(" · ").append(s.highDays)
                    if (s.reason.isNotBlank()) append(" · ").append(s.reason)
                    appendLine()
                }
            }
            val id = repository.saveReview(
                ReviewLog(
                    title = "涨停聚焦 ${focus.date}".trim(),
                    content = body.trim(),
                    reviewDate = System.currentTimeMillis()
                )
            )
            _messages.emit(UiMessage.Text("已写入复盘日志"))
            onSaved(id)
        }
    }

    fun deleteReview(log: ReviewLog) {
        viewModelScope.launch {
            repository.deleteReview(log)
            _messages.emit(UiMessage.Text("已删除复盘日志"))
        }
    }

    fun startCreateReview() {
        _editingReview.value = ReviewLog()
    }

    fun loadReviewForEdit(id: Long) {
        viewModelScope.launch {
            val log = repository.getReviewById(id)
            if (log != null) {
                _editingReview.value = log
            } else {
                startCreateReview()
                _messages.emit(UiMessage.Text("未找到该复盘日志"))
            }
        }
    }

    fun updateEditingReview(transform: (ReviewLog) -> ReviewLog) {
        _editingReview.update(transform)
    }

    fun saveEditingReview(onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val log = _editingReview.value
            if (log.title.isBlank() && log.content.isBlank()) {
                _messages.emit(UiMessage.Text("请填写标题或正文"))
                return@launch
            }
            val id = repository.saveReview(log)
            _messages.emit(UiMessage.Text("复盘日志已保存"))
            onSaved(id)
        }
    }

    fun startCreateLesson() {
        _editingLesson.value = LessonLog()
    }

    fun loadLessonForEdit(id: Long) {
        viewModelScope.launch {
            val log = repository.getLessonById(id)
            if (log != null) {
                _editingLesson.value = log
            } else {
                startCreateLesson()
                _messages.emit(UiMessage.Text("未找到这篇经验教训"))
            }
        }
    }

    fun updateEditingLesson(transform: (LessonLog) -> LessonLog) {
        _editingLesson.update(transform)
    }

    fun saveEditingLesson(onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val log = _editingLesson.value
            if (log.title.isBlank() && log.content.isBlank()) {
                _messages.emit(UiMessage.Text("请填写标题或正文"))
                return@launch
            }
            val id = repository.saveLesson(log)
            _messages.emit(UiMessage.Text("经验教训已保存"))
            onSaved(id)
        }
    }

    fun startCreateTrack() {
        _editingTrack.value = TrackLog(
            method = "趋势回踩·硬止损法",
            status = "观察中"
        )
    }

    fun loadTrackForEdit(id: Long) {
        viewModelScope.launch {
            val log = repository.getTrackById(id)
            if (log != null) {
                _editingTrack.value = log
            } else {
                startCreateTrack()
                _messages.emit(UiMessage.Text("未找到该跟踪日志"))
            }
        }
    }

    fun updateEditingTrack(transform: (TrackLog) -> TrackLog) {
        _editingTrack.update(transform)
    }

    fun saveEditingTrack(onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val log = _editingTrack.value
            if (log.symbol.isBlank()) {
                _messages.emit(UiMessage.Text("请填写标的名称"))
                return@launch
            }
            val id = repository.saveTrack(log)
            _messages.emit(UiMessage.Text("跟踪日志已保存"))
            onSaved(id)
        }
    }

    fun deleteTrack(log: TrackLog) {
        viewModelScope.launch {
            repository.deleteTrack(log)
            _messages.emit(UiMessage.Text("已删除跟踪日志"))
        }
    }

    fun deleteLesson(log: LessonLog) {
        viewModelScope.launch {
            repository.deleteLesson(log)
            _messages.emit(UiMessage.Text("已删除经验教训"))
        }
    }

    /** 完整 ZIP：交易(含图) + 复盘日志 + 战法 */
    fun exportFullBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    importExportHelper.exportFullZip(
                        uri = uri,
                        records = repository.getAll(),
                        reviewLogs = repository.getAllReviews(),
                        trackLogs = repository.getAllTracks(),
                        lessonLogs = repository.getAllLessons(),
                        strategies = StrategyCatalog.allGuides()
                    )
                }
            }.onSuccess {
                _messages.emit(UiMessage.Text("完整备份已导出（交易+图片+日志+战法）"))
            }.onFailure {
                _messages.emit(UiMessage.Text("导出失败：${it.message}"))
            }
        }
    }

    /** 生成备份并直接打开系统分享面板（微信/文件/邮件等） */
    fun shareFullBackup() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())
                    val fileName = "bookkeeping_full_$stamp.zip"
                    val file = importExportHelper.exportFullZipToCacheFile(
                        fileName = fileName,
                        records = repository.getAll(),
                        reviewLogs = repository.getAllReviews(),
                        trackLogs = repository.getAllTracks(),
                        lessonLogs = repository.getAllLessons(),
                        strategies = StrategyCatalog.allGuides()
                    )
                    val app = getApplication<Application>()
                    val uri = FileProvider.getUriForFile(
                        app,
                        "${app.packageName}.fileprovider",
                        file
                    )
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, fileName)
                        putExtra(Intent.EXTRA_TEXT, "记账完整备份（交易+图片+跟踪/复盘日志+战法）")
                        clipData = ClipData.newUri(app.contentResolver, fileName, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    Intent.createChooser(send, "分享备份到").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            }.onSuccess { chooser ->
                getApplication<Application>().startActivity(chooser)
                _messages.emit(UiMessage.Text("请选择要分享到的应用"))
            }.onFailure {
                _messages.emit(UiMessage.Text("导出失败：${it.message}"))
            }
        }
    }

    fun importFullBackup(uri: Uri, replace: Boolean) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val name = uri.lastPathSegment.orEmpty().lowercase()
                    val result = when {
                        name.endsWith(".zip") || name.contains("zip") ->
                            importExportHelper.importFullZip(uri)
                        else -> {
                            // 先试 ZIP，失败再当 JSON（部分文档选择器不带扩展名）
                            runCatching { importExportHelper.importFullZip(uri) }
                                .getOrElse { importExportHelper.importFromJsonUri(uri) }
                        }
                    }
                    if (replace) {
                        repository.replaceFullBackup(
                            result.records,
                            result.reviewLogs,
                            result.trackLogs,
                            result.lessonLogs
                        )
                    } else {
                        repository.mergeFullBackup(
                            result.records,
                            result.reviewLogs,
                            result.trackLogs,
                            result.lessonLogs
                        )
                    }
                    if (result.strategies.isNotEmpty()) {
                        UserStrategyStore.save(getApplication(), result.strategies)
                    } else if (replace) {
                        UserStrategyStore.clear(getApplication())
                    }
                    result
                }
            }.onSuccess { result ->
                _messages.emit(
                    UiMessage.Text(
                        "已导入 交易${result.records.size} / 跟踪${result.trackLogs.size} / " +
                            "复盘${result.reviewLogs.size} / 教训${result.lessonLogs.size} / " +
                            "战法${result.strategies.size} / 图${result.imagePaths.size}"
                    )
                )
            }.onFailure {
                _messages.emit(UiMessage.Text("导入失败：${it.message}"))
            }
        }
    }

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    importExportHelper.exportToJson(
                        uri,
                        repository.getAll(),
                        repository.getAllReviews(),
                        repository.getAllTracks(),
                        repository.getAllLessons(),
                        StrategyCatalog.allGuides()
                    )
                }
            }.onSuccess {
                _messages.emit(UiMessage.Text("JSON 导出成功"))
            }.onFailure {
                _messages.emit(UiMessage.Text("导出失败：${it.message}"))
            }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                importExportHelper.exportToCsv(uri, repository.getAll())
            }.onSuccess {
                _messages.emit(UiMessage.Text("CSV 导出成功"))
            }.onFailure {
                _messages.emit(UiMessage.Text("导出失败：${it.message}"))
            }
        }
    }

    fun importJson(uri: Uri, replace: Boolean) {
        importFullBackup(uri, replace)
    }

    fun importCsv(uri: Uri, replace: Boolean) {
        viewModelScope.launch {
            runCatching {
                val records = importExportHelper.importFromCsv(uri)
                if (replace) repository.replaceAll(records) else repository.mergeImport(records)
                records.size
            }.onSuccess { count ->
                _messages.emit(UiMessage.Text("已导入 $count 条 CSV 记录"))
            }.onFailure {
                _messages.emit(UiMessage.Text("导入失败：${it.message}"))
            }
        }
    }

    companion object {
        private const val LIST_PREFS = "trade_list_prefs"
        private const val KEY_METHOD = "method"
        private const val KEY_LIMIT_UP = "limit_up_status"
        private const val KEY_BUY_POINT = "buy_point"
        private const val KEY_STOCK_NATURE = "stock_nature"
        private const val KEY_SORT = "sort"
        private const val KEY_TIME = "time"

        fun factory(app: BookkeepingApp): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TradeViewModel(app, app.repository, app.importExportHelper) as T
                }
            }
    }
}
