package com.qingjian.checkin.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qingjian.checkin.data.CatalogParser
import com.qingjian.checkin.data.CatalogSource
import com.qingjian.checkin.data.CheckinEntry
import com.qingjian.checkin.data.RemoteCatalog
import com.qingjian.checkin.data.Store
import com.qingjian.checkin.data.StoredData
import com.qingjian.checkin.jump.JumpDispatcher
import com.qingjian.checkin.jump.JumpResult
import com.qingjian.checkin.remind.ReminderScheduler
import com.qingjian.checkin.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DayStat(
    val label: String,
    val date: String,
    val active: Boolean,
    val isToday: Boolean
)

data class UiState(
    val loaded: Boolean = false,
    val today: String = "",
    val todayLabel: String = "",
    val entries: List<CheckinEntry> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val doneIds: Set<String> = emptySet(),
    /** 首页清单：未签的在前（保持清单顺序），已签的沉底 */
    val ordered: List<CheckinEntry> = emptyList(),
    val installedPkgs: Set<String> = emptySet(),
    val reminderEnabled: Boolean = false,
    val reminderTime: String = "22:00",
    val catalogUrl: String = "",
    val lastSync: Long = 0L,
    val syncing: Boolean = false,
    val streak: Int = 0,
    val week: List<DayStat> = emptyList()
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val installedFlow = MutableStateFlow<Set<String>>(emptySet())

    private var lastStored: StoredData? = null

    /** 已发起跳转、正等待用户从目标 App 返回的入口 id */
    private var jumpingId: String? = null
    /** 跳转后本页 onStop 的时间点；0 表示还没离开过 */
    private var leftAt = 0L

    init {
        refreshInstalled()
        viewModelScope.launch {
            combine(store.data, installedFlow) { st, inst -> st to inst }
                .collect { (st, inst) ->
                    lastStored = st
                    _state.value = buildState(st, inst)
                }
        }
    }

    // ---------- 状态构建 ----------

    private fun buildState(st: StoredData, inst: Set<String>): UiState {
        val ctx = getApplication<Application>()
        val entries = CatalogSource.load(ctx, st)
        val ids = entries.map { it.id }.toSet()
        val selected = st.selectedIds.filter { it in ids }.toSet()
        val today = Dates.today()
        val done = st.history[today].orEmpty().filter { it in selected }.toSet()

        val picked = entries.filter { it.id in selected }
        val ordered = picked.filter { it.id !in done } + picked.filter { it.id in done }

        return UiState(
            loaded = true,
            today = today,
            todayLabel = Dates.prettyToday(),
            entries = entries,
            selectedIds = selected,
            doneIds = done,
            ordered = ordered,
            installedPkgs = inst,
            reminderEnabled = st.reminderEnabled,
            reminderTime = st.reminderTime,
            catalogUrl = st.catalogUrl,
            lastSync = st.lastSync,
            syncing = _state.value.syncing,
            streak = calcStreak(st.history, today),
            week = calcWeek(st.history, today)
        )
    }

    private fun calcStreak(history: Map<String, Set<String>>, today: String): Int {
        // 今天签过就从今天往回数，否则允许从昨天往回数（今天还没开始签不打断连续天数）
        var day = if (history[today].orEmpty().isNotEmpty()) today else Dates.addDays(today, -1)
        var n = 0
        var guard = 0
        while (history[day].orEmpty().isNotEmpty() && guard < 3660) {
            n++
            day = Dates.addDays(day, -1)
            guard++
        }
        return n
    }

    private fun calcWeek(history: Map<String, Set<String>>, today: String): List<DayStat> {
        return (6 downTo 0).map { back ->
            val date = Dates.addDays(today, -back)
            DayStat(
                label = if (back == 0) "今" else Dates.weekday(date).removePrefix("周"),
                date = date,
                active = history[date].orEmpty().isNotEmpty(),
                isToday = back == 0
            )
        }
    }

    private fun refreshInstalled() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val pkgs = (CatalogSource.builtIn(ctx).map { it.pkg } + _state.value.entries.map { it.pkg })
                .filter { it.isNotBlank() }
                .toSet()
            installedFlow.value = pkgs.filter { JumpDispatcher.isInstalled(ctx, it) }.toSet()
        }
    }

    private fun rerender() {
        lastStored?.let { _state.value = buildState(it, installedFlow.value) }
    }

    // ---------- 清单选择 ----------

    fun toggleSelect(id: String, on: Boolean) {
        viewModelScope.launch { store.select(id, on) }
    }

    // ---------- 打卡 ----------

    /** 手动勾选/撤销某个入口（点行首圆圈） */
    fun toggleDone(id: String) {
        val on = id !in _state.value.doneIds
        viewModelScope.launch { store.setDone(Dates.today(), id, on) }
    }

    private fun markDone(id: String) {
        viewModelScope.launch { store.setDone(Dates.today(), id, true) }
    }

    fun clearToday() {
        val today = Dates.today()
        val ids = _state.value.doneIds.toList()
        viewModelScope.launch {
            ids.forEach { store.setDone(today, it, false) }
            _messages.tryEmit("已清空今日打卡记录")
        }
    }

    // ---------- 跳转 + 切回自动划掉 ----------

    fun onJumpResult(id: String, result: JumpResult) {
        when (result) {
            is JumpResult.Launched -> {
                jumpingId = id
                leftAt = 0L
            }
            is JumpResult.NotInstalled -> {
                jumpingId = null
                _messages.tryEmit("未检测到「${result.name}」，请确认已安装（包名 ${result.pkg}）")
            }
            is JumpResult.Failed -> {
                jumpingId = null
                _messages.tryEmit("跳转失败：${result.reason}")
            }
        }
    }

    /** Activity.onStop：如果正在等待跳转结果，记下离开时刻 */
    fun onActivityStopped() {
        if (jumpingId != null && leftAt == 0L) {
            leftAt = SystemClock.elapsedRealtime()
        }
    }

    /** Activity.onResume：从目标 App 回来 → 自动把刚才那一行划掉沉底 */
    fun onActivityResumed() {
        refreshInstalled()
        // 跨天场景：回到前台时日期变了，重算一次
        if (lastStored != null && _state.value.today != Dates.today()) {
            rerender()
        }
        val id = jumpingId
        if (id == null || leftAt == 0L) return
        val stayed = SystemClock.elapsedRealtime() - leftAt
        jumpingId = null
        leftAt = 0L
        if (stayed >= 400L) {
            markDone(id)
        }
    }

    // ---------- 云端清单 ----------

    fun refreshCatalog() {
        val s = _state.value
        if (s.syncing) return
        val url = s.catalogUrl.trim()
        if (url.isBlank()) {
            _messages.tryEmit("未配置云端清单地址，继续使用内置清单")
            return
        }
        _state.update { it.copy(syncing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { RemoteCatalog.fetch(url) }
            result.onSuccess { json ->
                val parsed = CatalogParser.parse(json)
                if (parsed.isEmpty()) {
                    _messages.tryEmit("云端清单格式不正确（entries 为空），已保留原清单")
                } else {
                    store.saveRemoteCatalog(json, System.currentTimeMillis())
                    refreshInstalled()
                    _messages.tryEmit("清单已更新：共 ${parsed.size} 个入口")
                }
            }.onFailure { e ->
                _messages.tryEmit("刷新失败：${e.message ?: "网络异常"}，已保留本地清单")
            }
            _state.update { it.copy(syncing = false) }
        }
    }

    fun setCatalogUrl(url: String) {
        viewModelScope.launch { store.setCatalogUrl(url) }
    }

    // ---------- 入口覆盖编辑 ----------

    fun saveOverride(id: String, uri: String, pkg: String) {
        viewModelScope.launch {
            store.setOverride(
                id,
                uri = uri.trim().ifEmpty { null },
                pkg = pkg.trim().ifEmpty { null }
            )
            refreshInstalled()
        }
    }

    fun resetOverride(id: String) {
        viewModelScope.launch {
            store.resetOverride(id)
            refreshInstalled()
        }
    }

    // ---------- 提醒 ----------

    fun setReminder(enabled: Boolean, time: String) {
        viewModelScope.launch {
            store.setReminder(enabled, time)
            ReminderScheduler.schedule(getApplication(), time, enabled)
        }
    }
}
