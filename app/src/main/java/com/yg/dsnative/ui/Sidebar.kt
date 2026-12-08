package com.yg.dsnative.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.dsnative.vm.ChatViewModel
import com.yg.dsnative.ui.icons.IcSliders
import com.yg.dsnative.vm.Session

/**
 * 左侧历史侧栏。尺寸照真机：宽 286dp，搜索框高 37dp 圆角 18dp，
 * 选中项底色 #283142、文字 #679EFE。
 */
@Composable
fun Sidebar(vm: ChatViewModel, width: Dp, onOpenSettings: () -> Unit) {
    val ds = LocalDs.current
    val ctx = LocalContext.current
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<Session?>(null) }
    var renameText by remember { mutableStateOf("") }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFromUri(ctx, uri)
    }

    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(ds.bg)
            .padding(horizontal = 12.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // 搜索
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(37.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(ds.surfaceHigh)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = ds.textTertiary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = vm.searchQuery,
                onValueChange = { vm.searchQuery = it },
                modifier = Modifier.weight(1f),
                textStyle = DsType.bodySmall.copy(color = ds.text),
                cursorBrush = SolidColor(ds.accent),
                singleLine = true,
                decorationBox = { inner ->
                    Box {
                        if (vm.searchQuery.isEmpty()) {
                            Text("搜索对话内容...", style = DsType.bodySmall, color = ds.textTertiary)
                        }
                        inner()
                    }
                },
            )
            if (vm.searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "清空",
                    tint = ds.textTertiary,
                    modifier = Modifier
                        .size(15.dp)
                        .clip(CircleShape)
                        .clickable { vm.searchQuery = "" },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 分组列表
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            val groups = vm.filteredGroups
            if (groups.isEmpty()) {
                Text(
                    "还没有对话",
                    style = DsType.bodySmall,
                    color = ds.textTertiary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                )
                Text(
                    "＋ 导入历史",
                    style = DsType.bodySmall,
                    color = ds.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            importLauncher.launch(
                                arrayOf("application/zip", "application/json", "text/plain", "*/*")
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
            groups.forEach { g ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = g.label,
                        style = DsType.bodySmall.copy(fontSize = 13.sp),
                        color = ds.textTertiary,
                    )
                    Spacer(Modifier.weight(1f))
                }
                g.items.forEach { s ->
                    SessionRow(
                        s = s,
                        selected = s.id == vm.currentId,
                        onClick = { vm.openSession(s.id) },
                        onLongClick = { menuFor = s.id },
                    )
                    Box {
                        DropdownMenu(
                            expanded = menuFor == s.id,
                            onDismissRequest = { menuFor = null },
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (s.pinned) "取消置顶" else "置顶", style = DsType.bodySmall) },
                                onClick = {
                                    vm.togglePin(s.id)
                                    menuFor = null
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("重命名", style = DsType.bodySmall) },
                                onClick = {
                                    renameFor = s
                                    renameText = s.title
                                    menuFor = null
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除", style = DsType.bodySmall, color = ds.danger) },
                                onClick = {
                                    vm.deleteSession(s.id)
                                    menuFor = null
                                },
                            )
                        }
                    }
                }
                if (g.label == "置顶") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(1.dp)
                            .background(ds.borderThin)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // 底部：模型 + 设置
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ds.borderThin)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            var modelMenu by remember { mutableStateOf(false) }
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { modelMenu = true }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = vm.store.model.ifBlank { "选择模型" },
                        style = DsType.bodySmall.copy(fontSize = 13.sp),
                        color = ds.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp),
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = ds.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                    val models = vm.store.modelsOf()
                    Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        models.forEach { m ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        m,
                                        style = DsType.bodySmall,
                                        color = if (m == vm.store.model) ds.accent else ds.text,
                                    )
                                },
                                onClick = {
                                    vm.store.saveModel(m)
                                    modelMenu = false
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                IcSliders(size = 18.dp, tint = ds.textTertiary)
            }
        }
    }

    renameFor?.let { s ->
        AlertDialog(
            onDismissRequest = { renameFor = null },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) vm.renameSession(s.id, renameText.trim())
                    renameFor = null
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renameFor = null }) { Text("取消") }
            },
            title = { Text("重命名对话", style = DsType.title) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LocalDs.current.surface)
                        .padding(12.dp)
                ) {
                    BasicTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = DsType.bodySmall.copy(color = LocalDs.current.text),
                        cursorBrush = SolidColor(LocalDs.current.accent),
                        singleLine = true,
                    )
                }
            },
            containerColor = LocalDs.current.surfaceHigh,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionRow(
    s: Session,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ds.accentSoft else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = s.title,
            style = DsType.bodySmall.copy(fontSize = 15.sp),
            color = if (selected) ds.accent else ds.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
