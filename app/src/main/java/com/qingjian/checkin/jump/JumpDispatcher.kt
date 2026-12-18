package com.qingjian.checkin.jump

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.qingjian.checkin.data.CheckinEntry

sealed interface JumpResult {
    /** 已成功拉起目标 App，via 表示走的是深链还是包名 */
    data class Launched(val via: String) : JumpResult
    /** 没检测到目标 App 安装 */
    data class NotInstalled(val name: String, val pkg: String) : JumpResult
    data class Failed(val reason: String) : JumpResult
}

/**
 * 只负责「把用户送到签到门口」：
 * 1. 有 uri 且系统能解析 → 直接 startActivity(VIEW uri)
 * 2. 否则用包名取启动 Intent 打开 App
 * 3. 都没成功 → 报告未安装/失败，由界面提示
 */
object JumpDispatcher {

    fun isInstalled(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val pm = ctx.packageManager
        return try {
            pm.getLaunchIntentForPackage(pkg) != null || pm.getPackageInfo(pkg, 0) != null
        } catch (e: Exception) {
            false
        }
    }

    fun jump(activity: Activity, entry: CheckinEntry): JumpResult {
        val pm = activity.packageManager

        if (entry.uri.isNotBlank()) {
            val launched = try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(entry.uri))
                if (intent.resolveActivity(pm) != null) {
                    activity.startActivity(intent)
                    true
                } else {
                    false
                }
            } catch (e: Exception) {
                false
            }
            if (launched) return JumpResult.Launched("uri")
        }

        val launch = pm.getLaunchIntentForPackage(entry.pkg)
            ?: return JumpResult.NotInstalled(entry.name, entry.pkg)

        return try {
            activity.startActivity(launch)
            JumpResult.Launched("package")
        } catch (e: Exception) {
            JumpResult.Failed(e.message ?: "无法启动目标应用")
        }
    }
}
