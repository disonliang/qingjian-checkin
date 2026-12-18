package com.qingjian.checkin.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.qingjian.checkin.util.Dates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "qingjian")

/** 全部本地状态的一次快照 */
data class StoredData(
    val selectedIds: Set<String> = emptySet(),
    val history: Map<String, Set<String>> = emptyMap(),
    val remoteCatalog: String = "",
    val overrides: Map<String, EntryOverride> = emptyMap(),
    val reminderEnabled: Boolean = false,
    val reminderTime: String = "22:00",
    val catalogUrl: String = "",
    val lastSync: Long = 0L
)

/**
 * 用 DataStore Preferences 存所有状态：
 * - 选中清单 / 每日打卡记录（JSON 字符串）/ 云端清单缓存 / 本地覆盖 / 提醒设置
 * 不存任何账号、密码、Cookie。
 */
class Store(private val context: Context) {

    private object Keys {
        val selected = stringSetPreferencesKey("selected_ids")
        val history = stringPreferencesKey("history_json")
        val remote = stringPreferencesKey("remote_catalog")
        val overrides = stringPreferencesKey("overrides_json")
        val remEnabled = booleanPreferencesKey("reminder_enabled")
        val remTime = stringPreferencesKey("reminder_time")
        val url = stringPreferencesKey("catalog_url")
        val lastSync = longPreferencesKey("last_sync")
    }

    val data: Flow<StoredData> = context.dataStore.data.map { p ->
        StoredData(
            selectedIds = p[Keys.selected]?.toSet() ?: emptySet(),
            history = parseHistory(p[Keys.history].orEmpty()),
            remoteCatalog = p[Keys.remote].orEmpty(),
            overrides = parseOverrides(p[Keys.overrides].orEmpty()),
            reminderEnabled = p[Keys.remEnabled] ?: false,
            reminderTime = p[Keys.remTime] ?: "22:00",
            catalogUrl = p[Keys.url].orEmpty(),
            lastSync = p[Keys.lastSync] ?: 0L
        )
    }

    suspend fun select(id: String, on: Boolean) {
        context.dataStore.edit { p ->
            val cur = p[Keys.selected]?.toMutableSet() ?: mutableSetOf()
            if (on) cur.add(id) else cur.remove(id)
            p[Keys.selected] = cur
        }
    }

    suspend fun setDone(date: String, id: String, on: Boolean) {
        context.dataStore.edit { p ->
            val map = parseHistory(p[Keys.history].orEmpty()).toMutableMap()
            val set = (map[date] ?: emptySet()).toMutableSet()
            if (on) set.add(id) else set.remove(id)
            if (set.isEmpty()) map.remove(date) else map[date] = set
            p[Keys.history] = encodeHistory(prune(map))
        }
    }

    suspend fun saveRemoteCatalog(json: String, syncedAt: Long) {
        context.dataStore.edit { p ->
            p[Keys.remote] = json
            p[Keys.lastSync] = syncedAt
        }
    }

    suspend fun setOverride(id: String, uri: String?, pkg: String?) {
        context.dataStore.edit { p ->
            val map = parseOverrides(p[Keys.overrides].orEmpty()).toMutableMap()
            map[id] = EntryOverride(uri = uri, pkg = pkg)
            p[Keys.overrides] = encodeOverrides(map)
        }
    }

    suspend fun resetOverride(id: String) {
        context.dataStore.edit { p ->
            val map = parseOverrides(p[Keys.overrides].orEmpty()).toMutableMap()
            map.remove(id)
            p[Keys.overrides] = encodeOverrides(map)
        }
    }

    suspend fun setReminder(enabled: Boolean, time: String) {
        context.dataStore.edit { p ->
            p[Keys.remEnabled] = enabled
            p[Keys.remTime] = time
        }
    }

    suspend fun setCatalogUrl(url: String) {
        context.dataStore.edit { p -> p[Keys.url] = url.trim() }
    }

    // ---------- JSON 编解码 ----------

    private fun parseHistory(s: String): Map<String, Set<String>> {
        if (s.isBlank()) return emptyMap()
        return try {
            val o = JSONObject(s)
            val m = HashMap<String, Set<String>>()
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val a = o.optJSONArray(k) ?: continue
                val set = HashSet<String>()
                for (i in 0 until a.length()) set.add(a.optString(i))
                if (set.isNotEmpty()) m[k] = set
            }
            m
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun encodeHistory(m: Map<String, Set<String>>): String {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, JSONArray(v.toList())) }
        return o.toString()
    }

    /** 只保留最近 180 天记录，避免 DataStore 无限膨胀 */
    private fun prune(m: Map<String, Set<String>>): Map<String, Set<String>> {
        val cutoff = Dates.addDays(Dates.today(), -180)
        return m.filterKeys { it >= cutoff }
    }

    private fun parseOverrides(s: String): Map<String, EntryOverride> {
        if (s.isBlank()) return emptyMap()
        return try {
            val o = JSONObject(s)
            val m = HashMap<String, EntryOverride>()
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val e = o.optJSONObject(k) ?: continue
                m[k] = EntryOverride(
                    uri = if (e.has("uri") && !e.isNull("uri")) e.optString("uri") else null,
                    pkg = if (e.has("pkg") && !e.isNull("pkg")) e.optString("pkg") else null
                )
            }
            m
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun encodeOverrides(m: Map<String, EntryOverride>): String {
        val o = JSONObject()
        m.forEach { (k, v) ->
            val e = JSONObject()
            if (v.uri != null) e.put("uri", v.uri) else e.put("uri", JSONObject.NULL)
            if (v.pkg != null) e.put("pkg", v.pkg) else e.put("pkg", JSONObject.NULL)
            o.put(k, e)
        }
        return o.toString()
    }
}
