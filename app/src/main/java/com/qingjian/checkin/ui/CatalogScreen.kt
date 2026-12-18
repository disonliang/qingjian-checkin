package com.qingjian.checkin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qingjian.checkin.data.CheckinEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    state: UiState,
    onToggleSelect: (String, Boolean) -> Unit,
    onSaveOverride: (String, String, String) -> Unit,
    onResetOverride: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf("全部") }
    var editing by remember { mutableStateOf<CheckinEntry?>(null) }

    val entries = state.entries
    val cats = remember(entries) { listOf("全部") + entries.map { it.category }.distinct() }
    val q = query.trim()
    val filtered = entries.filter { e ->
        (cat == "全部" || e.category == cat) &&
            (q.isEmpty() || e.name.contains(q, true) || e.id.contains(q, true) || e.pkg.contains(q, true))
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "全部入口",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "勾选的会出现在今日清单；共 ${entries.size} 个内置入口，可通过云端清单更新",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索名称 / 包名") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cats, key = { it }) { c ->
                FilterChip(
                    selected = cat == c,
                    onClick = { cat = c },
                    label = { Text(c) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(filtered, key = { it.id }) { e ->
                CatalogRow(
                    entry = e,
                    checked = e.id in state.selectedIds,
                    installed = e.pkg in state.installedPkgs,
                    onCheckedChange = { on -> onToggleSelect(e.id, on) },
                    onEdit = { editing = e }
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = "没有匹配的入口",
                        modifier = Modifier.padding(vertical = 28.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    editing?.let { e ->
        EditEntryDialog(
            entry = e,
            onDismiss = { editing = null },
            onSave = { uri, pkg ->
                onSaveOverride(e.id, uri, pkg)
                editing = null
            },
            onReset = {
                onResetOverride(e.id)
                editing = null
            }
        )
    }
}

@Composable
private fun CatalogRow(
    entry: CheckinEntry,
    checked: Boolean,
    installed: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (installed) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (installed) "已安装" else "未安装",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (installed) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${entry.category} · ${entry.pkg}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.uri.isNotBlank()) {
                Text(
                    text = entry.uri,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onEdit) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "编辑入口",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: CheckinEntry,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onReset: () -> Unit
) {
    var uri by remember(entry.id) { mutableStateOf(entry.uri) }
    var pkg by remember(entry.id) { mutableStateOf(entry.pkg) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("校正「${entry.name}」") },
        text = {
            Column {
                Text(
                    text = "改完立即生效，仅保存在本机。uri 留空则直接按包名打开 App。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = uri,
                    onValueChange = { uri = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("跳转链接 uri") },
                    placeholder = { Text("如 taobao:// 或 https://…") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("包名 pkg") },
                    singleLine = true
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onReset) {
                    Text("恢复默认")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(uri, pkg) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
