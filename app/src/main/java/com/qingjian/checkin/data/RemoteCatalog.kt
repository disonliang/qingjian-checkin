package com.qingjian.checkin.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 云端清单拉取：返回原始 JSON 文本，由调用方校验格式 */
object RemoteCatalog {

    fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "QingJianCheckin/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
