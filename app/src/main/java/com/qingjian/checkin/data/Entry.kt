package com.qingjian.checkin.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一个签到入口。
 *
 * @param id       稳定标识，打卡记录/选中状态都按它存，云端更新清单时 id 不要改
 * @param uri      深链 scheme，空字符串表示直接按包名打开 App
 * @param pkg      目标 App 包名（用于安装检测和兜底启动）
 */
data class CheckinEntry(
    val id: String,
    val name: String,
    val category: String,
    val pkg: String,
    val uri: String = "",
    val hint: String = ""
)

/** 用户本地对某条入口的覆盖（uri / pkg 均可单独改） */
data class EntryOverride(
    val uri: String? = null,
    val pkg: String? = null
)

object CatalogParser {

    /** 解析 {"entries":[...]} 结构；格式不合法或 entries 为空时返回空列表 */
    fun parse(json: String): List<CheckinEntry> {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            return emptyList()
        }
        val arr = root.optJSONArray("entries") ?: return emptyList()
        val out = ArrayList<CheckinEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val name = o.optString("name").trim()
            val pkg = o.optString("pkg").trim()
            if (id.isEmpty() || name.isEmpty()) continue
            out.add(
                CheckinEntry(
                    id = id,
                    name = name,
                    category = o.optString("category").ifBlank { "其他" },
                    pkg = pkg,
                    uri = o.optString("uri").trim(),
                    hint = o.optString("hint").trim()
                )
            )
        }
        return out
    }

    fun applyOverrides(
        list: List<CheckinEntry>,
        overrides: Map<String, EntryOverride>
    ): List<CheckinEntry> = list.map { e ->
        val o = overrides[e.id]
        if (o == null) e else e.copy(
            uri = o.uri ?: e.uri,
            pkg = (o.pkg ?: e.pkg).ifBlank { e.pkg }
        )
    }
}
