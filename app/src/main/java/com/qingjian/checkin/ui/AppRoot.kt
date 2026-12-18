package com.qingjian.checkin.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qingjian.checkin.data.CheckinEntry
import com.qingjian.checkin.jump.JumpDispatcher
import com.qingjian.checkin.jump.JumpResult

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ctx = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg, withDismissAction = true)
        }
    }

    val onJump: (CheckinEntry) -> Unit = { entry ->
        val act = ctx.findActivity()
        if (act == null) {
            vm.onJumpResult(entry.id, JumpResult.Failed("缺少 Activity 上下文"))
        } else {
            vm.onJumpResult(entry.id, JumpDispatcher.jump(act, entry))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                    label = { Text("今日") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("入口") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("设置") }
                )
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            if (state.loaded) {
                when (tab) {
                    0 -> HomeScreen(
                        state = state,
                        onToggleDone = vm::toggleDone,
                        onJump = onJump,
                        onRefresh = vm::refreshCatalog,
                        onGoCatalog = { tab = 1 }
                    )
                    1 -> CatalogScreen(
                        state = state,
                        onToggleSelect = vm::toggleSelect,
                        onSaveOverride = vm::saveOverride,
                        onResetOverride = vm::resetOverride
                    )
                    else -> SettingsScreen(
                        state = state,
                        onSetReminder = vm::setReminder,
                        onSetCatalogUrl = vm::setCatalogUrl,
                        onRefresh = vm::refreshCatalog,
                        onClearToday = vm::clearToday
                    )
                }
            }
        }
    }
}
