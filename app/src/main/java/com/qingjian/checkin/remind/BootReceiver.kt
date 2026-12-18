package com.qingjian.checkin.remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.qingjian.checkin.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 开机 / 应用更新 / 精确闹钟权限变化后，恢复每日提醒 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val st = Store(app).data.first()
                if (st.reminderEnabled) {
                    ReminderScheduler.schedule(app, st.reminderTime, true)
                }
            } catch (e: Exception) {
                // 忽略
            } finally {
                pending.finish()
            }
        }
    }
}
