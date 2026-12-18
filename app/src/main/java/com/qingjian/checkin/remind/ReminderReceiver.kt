package com.qingjian.checkin.remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.qingjian.checkin.data.CatalogSource
import com.qingjian.checkin.data.Store
import com.qingjian.checkin.util.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 到点触发：读本地状态，若今天选中的清单还有没签完的，发通知；
 * 无论是否发通知，都把明天的闹钟重新排上。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = Store(app)
                val st = store.data.first()
                // 先排下一次，避免后面异常导致提醒断档
                ReminderScheduler.schedule(app, st.reminderTime, st.reminderEnabled)
                if (!st.reminderEnabled) return@launch

                val today = Dates.today()
                val done = st.history[today].orEmpty()
                val entries = CatalogSource.load(app, st)
                val todo = entries.filter { it.id in st.selectedIds && it.id !in done }
                if (todo.isNotEmpty()) {
                    Notifier.showReminder(app, todo.size, todo.map { it.name })
                }
            } catch (e: Exception) {
                // 静默失败，不阻塞广播
            } finally {
                pending.finish()
            }
        }
    }
}
