package com.qingjian.checkin.data

import android.content.Context

/**
 * 清单来源：云端缓存优先，缓存不可用时回退到 assets/catalog.json 内置清单，
 * 最后叠加用户本地覆盖（在「全部入口」里手动改过的 uri / pkg）。
 */
object CatalogSource {

    private var builtInCache: List<CheckinEntry>? = null

    fun builtIn(ctx: Context): List<CheckinEntry> {
        builtInCache?.let { return it }
        val list = try {
            ctx.assets.open("catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                .let(CatalogParser::parse)
        } catch (e: Exception) {
            emptyList()
        }
        builtInCache = list
        return list
    }

    fun load(ctx: Context, st: StoredData): List<CheckinEntry> {
        val remote = if (st.remoteCatalog.isNotBlank()) {
            CatalogParser.parse(st.remoteCatalog)
        } else {
            emptyList()
        }
        val base = remote.ifEmpty { builtIn(ctx) }
        return CatalogParser.applyOverrides(base, st.overrides)
    }
}
