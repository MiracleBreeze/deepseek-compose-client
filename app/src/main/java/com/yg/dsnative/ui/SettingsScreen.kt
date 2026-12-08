package com.yg.dsnative.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.dsnative.data.Effort
import com.yg.dsnative.data.PromptPreset
import com.yg.dsnative.data.Provider
import com.yg.dsnative.data.ProviderKind
import com.yg.dsnative.ui.anim.GlobeIcon
import com.yg.dsnative.ui.anim.RingGlyph
import com.yg.dsnative.ui.icons.IcBackCircle
import com.yg.dsnative.ui.icons.IcChat
import com.yg.dsnative.ui.icons.IcChevronRight
import com.yg.dsnative.ui.icons.IcDatabase
import com.yg.dsnative.ui.icons.IcInfo
import com.yg.dsnative.ui.icons.IcPalette
import com.yg.dsnative.ui.icons.IcSliders
import com.yg.dsnative.ui.icons.IcUser
import com.yg.dsnative.vm.ChatViewModel

private enum class Page { ROOT, PROVIDERS, ADVANCED, PRESETS }

/** 设置整页：顶部返回圆钮 + 居中标题，内容按「分组卡片 + 行」排，和官方 2.10.1 一致。 */
@Composable
fun SettingsScreen(vm: ChatViewModel, onClose: () -> Unit) {
    val ds = LocalDs.current
    var page by remember { mutableStateOf(Page.ROOT) }
    BackHandler(enabled = page != Page.ROOT) { page = Page.ROOT }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ds.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp)
                    .size(32.dp)
                    .clickable {
                        if (page == Page.ROOT) onClose() else page = Page.ROOT
                    },
                contentAlignment = Alignment.Center,
            ) {
                IcBackCircle(size = 30.dp, tint = ds.text)
            }
            Text(
                text = when (page) {
                    Page.ROOT -> "设置"
                    Page.PROVIDERS -> "供应商与模型"
                    Page.ADVANCED -> "高级参数"
                    Page.PRESETS -> "提示词预设"
                },
                style = DsType.body.copy(fontSize = 17.sp),
                color = ds.text,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                when (page) {
                    Page.ROOT -> RootPage(vm, onClose) { page = it }
                    Page.PROVIDERS -> ProvidersPage(vm)
                    Page.ADVANCED -> AdvancedPage(vm)
                    Page.PRESETS -> PresetsPage(vm)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- 根页

@Composable
private fun RootPage(vm: ChatViewModel, onClose: () -> Unit, go: (Page) -> Unit) {
    val store = vm.store
    val ctx = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFromUri(ctx, uri)
    }
    SectionLabel("账户")
    Group {
        NavRow({ c -> IcUser(18.dp, c) }, "供应商与模型", store.activeProvider.label) { go(Page.PROVIDERS) }
        NavRow({ c -> IcDatabase(18.dp, c) }, "模型", store.model.ifBlank { "未选择" }) { go(Page.PROVIDERS) }
    }
    SectionLabel("应用")
    Group {
        NavRow({ c -> IcPalette(18.dp, c) }, "外观", listOf("跟随系统", "浅色", "深色")[store.darkMode]) {
            store.saveDarkMode((store.darkMode + 1) % 3)
        }
        NavRow({ c -> IcSliders(18.dp, c) }, "高级参数", if (store.advancedEnabled) "已开启" else "已关闭") {
            go(Page.ADVANCED)
        }
        NavRow({ c -> IcChat(18.dp, c) }, "提示词预设", "${store.presets.size} 个") { go(Page.PRESETS) }
    }
    SectionLabel("数据")
    Group {
        NavRow({ c -> IcDatabase(18.dp, c) }, "导入历史", "DeepSeek 导出 zip") {
            importLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*"))
        }
    }
    SectionLabel("联网")
    Group {
        SwitchRow({ c -> IcChat(18.dp, c) }, "智能搜索", store.webSearch) { store.saveWebSearch(it) }
        if (store.activeProvider.kind == ProviderKind.OPENAI) {
            var editing by remember { mutableStateOf(false) }
            NavRow({ c -> IcDatabase(18.dp, c) }, "Exa API Key", if (store.exaKey.isBlank()) "未填写" else "已填写") {
                editing = true
            }
            if (editing) {
                EditDialog(
                    title = "Exa API Key",
                    initial = store.exaKey,
                    secret = true,
                    onDismiss = { editing = false },
                    onSave = { store.saveExaKey(it); editing = false },
                )
            }
        }
    }
    SectionLabel("关于")
    Group {
        NavRow({ c -> IcInfo(18.dp, c) }, "版本", com.yg.dsnative.BuildConfig.VERSION_NAME) { }
        NavRow({ c -> IcInfo(18.dp, c) }, "服务协议", "") { onClose() }
    }
}

// ---------------------------------------------------------------------- 供应商

@Composable
private fun ProvidersPage(vm: ChatViewModel) {
    val store = vm.store
    val ds = LocalDs.current
    val active = store.activeProvider
    var kindMenu by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<EditField?>(null) }
    var newModel by remember { mutableStateOf("") }

    SectionLabel("供应商")
    Group {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                store.providers.take(3).forEach { p ->
                    ProviderChip(p.label, p.id == store.activeProviderId) { store.setActiveProvider(p.id) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                store.providers.drop(3).forEach { p ->
                    ProviderChip(p.label, p.id == store.activeProviderId) { store.setActiveProvider(p.id) }
                }
                ProviderChip("＋ 新建", false) {
                    val id = "custom-" + System.currentTimeMillis()
                    store.addProvider(
                        Provider(id = id, label = "新供应商", kind = ProviderKind.OPENAI, baseUrl = "https://")
                    )
                    store.setActiveProvider(id)
                }
            }
        }
    }

    SectionLabel("配置")
    Group {
        NavRow(null, "名称", active.label) { editing = EditField.NAME }
        Box {
            NavRow(null, "协议", active.kind.label) { kindMenu = true }
            DropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                ProviderKind.entries.forEach { k ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(k.label, style = DsType.bodySmall, color = ds.text)
                                Text(k.hint, style = DsType.xs, color = ds.textTertiary)
                            }
                        },
                        onClick = {
                            store.updateProvider(active.copy(kind = k))
                            kindMenu = false
                        },
                    )
                }
            }
        }
        NavRow(null, "Base URL", active.baseUrl) { editing = EditField.BASE }
        NavRow(null, "API Key", if (store.apiKeyOf(active.id).isBlank()) "未填写" else "已填写") {
            editing = EditField.KEY
        }
    }

    SectionLabel("模型")
    Group {
        NavRow(
            null,
            if (vm.fetchingModels) "正在获取…" else "获取模型列表",
            "${active.models.size} 个",
        ) { vm.fetchModels(active.id) { toast = it } }
        active.models.take(if (active.models.size > 6) 6 else active.models.size).forEach { m ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { store.saveModel(m) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = m,
                    style = DsType.bodySmall,
                    color = if (m == store.model) ds.accent else ds.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (m == store.model) {
                    Text("当前", style = DsType.xs, color = ds.accent)
                } else {
                    Text(
                        "移除",
                        style = DsType.xs,
                        color = ds.textTertiary,
                        modifier = Modifier.clickable { store.removeModel(m) },
                    )
                }
            }
            RowDivider()
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ds.surfaceHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                BasicTextField(
                    value = newModel,
                    onValueChange = { newModel = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = DsType.bodySmall.copy(color = ds.text),
                    cursorBrush = SolidColor(ds.accent),
                    singleLine = true,
                    decorationBox = { inner ->
                        Box {
                            if (newModel.isEmpty()) {
                                Text("手动添加模型 ID", style = DsType.bodySmall, color = ds.textTertiary)
                            }
                            inner()
                        }
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "添加",
                style = DsType.bodySmall,
                color = ds.accent,
                modifier = Modifier.clickable {
                    store.addModel(newModel)
                    newModel = ""
                },
            )
        }
    }

    if (!active.builtin) {
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ds.surface)
                .clickable { store.removeProvider(active.id) }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("删除此供应商", style = DsType.bodySmall, color = ds.danger)
        }
    }

    toast?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, style = DsType.xs, color = ds.accent, modifier = Modifier.padding(start = 8.dp))
    }

    when (editing) {
        EditField.NAME -> EditDialog(
            "供应商名称", active.label,
            onDismiss = { editing = null },
            onSave = { store.updateProvider(active.copy(label = it)); editing = null },
        )
        EditField.BASE -> EditDialog(
            "Base URL", active.baseUrl,
            onDismiss = { editing = null },
            onSave = { store.updateProvider(active.copy(baseUrl = it)); editing = null },
        )
        EditField.KEY -> EditDialog(
            "API Key", store.apiKeyOf(active.id), secret = true,
            onDismiss = { editing = null },
            onSave = { store.setApiKey(active.id, it); editing = null },
        )
        null -> Unit
    }
}

private enum class EditField { NAME, BASE, KEY }

// ---------------------------------------------------------------------- 高级

@Composable
private fun AdvancedPage(vm: ChatViewModel) {
    val store = vm.store
    val ds = LocalDs.current
    val dim = if (store.advancedEnabled) 1f else 0.45f

    SectionLabel("总开关")
    Group {
        SwitchRow({ c -> IcSliders(18.dp, c) }, "启用高级参数", store.advancedEnabled) { store.setAdvanced(it) }
    }
    Text(
        "关闭时温度、上限、系统提示词全部走默认值（0.7 / 4096），system 字段不发送。",
        style = DsType.xs,
        color = ds.textTertiary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )

    SectionLabel("生成参数")
    Group {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("温度", style = DsType.bodySmall, color = ds.text)
                Spacer(Modifier.weight(1f))
                Text("%.2f".format(store.temperature), style = DsType.xs, color = ds.textTertiary)
            }
            Slider(
                value = store.temperature,
                onValueChange = { if (store.advancedEnabled) store.saveTemperature(it) },
                valueRange = 0f..2f,
                enabled = store.advancedEnabled,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最大输出", style = DsType.bodySmall, color = ds.text)
                Spacer(Modifier.weight(1f))
                Text("${store.maxTokens}", style = DsType.xs, color = ds.textTertiary)
            }
            Slider(
                value = store.maxTokens.toFloat(),
                onValueChange = { if (store.advancedEnabled) store.saveMaxTokens(it.toInt()) },
                valueRange = 256f..32768f,
                enabled = store.advancedEnabled,
            )
        }
    }

    SectionLabel("系统提示词")
    Group {
        Box(modifier = Modifier.padding(14.dp).fillMaxWidth()) {
            BasicTextField(
                value = store.systemPrompt,
                onValueChange = { if (store.advancedEnabled) store.saveSystemPrompt(it) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                textStyle = DsType.bodySmall.copy(color = ds.text, lineHeight = 22.sp),
                cursorBrush = SolidColor(ds.accent),
                enabled = store.advancedEnabled,
                decorationBox = { inner ->
                    Box {
                        if (store.systemPrompt.isEmpty()) {
                            Text("留空则不发送 system", style = DsType.bodySmall, color = ds.textTertiary)
                        }
                        inner()
                    }
                },
            )
        }
    }

    SectionLabel("思考强度")
    Group {
        Effort.entries.forEach { e ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { store.saveEffort(e) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (e.isThinking) RingGlyph(size = 15.dp, tint = ds.textSecondary)
                else Box(Modifier.size(15.dp))
                Spacer(Modifier.width(12.dp))
                Text(e.label, style = DsType.bodySmall, color = ds.text, modifier = Modifier.weight(1f))
                if (e == store.effort) Text("当前", style = DsType.xs, color = ds.accent)
            }
            if (e != Effort.MAX) RowDivider()
        }
    }

    SectionLabel("附件")
    Group {
        SwitchRow(null, "图片按文件读", store.fileTextOnly) {
            if (store.advancedEnabled) store.saveFileTextOnly(it)
        }
    }

    Spacer(Modifier.height(20.dp))
    Text(
        text = "参数区当前透明度 ${"%.0f".format(dim * 100)}%",
        style = DsType.xs,
        color = Color.Transparent,
    )
}

// ---------------------------------------------------------------------- 预设

@Composable
private fun PresetsPage(vm: ChatViewModel) {
    val store = vm.store
    val ds = LocalDs.current
    var formName by remember { mutableStateOf("") }
    var formBody by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf("") }

    SectionLabel("会话预设")
    Group {
        store.presets.forEachIndexed { i, p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { store.setSessionPreset(p.id) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, style = DsType.bodySmall, color = ds.text)
                        if (p.builtin) {
                            Spacer(Modifier.width(6.dp))
                            Text("内置", style = DsType.xs, color = ds.textTertiary)
                        }
                    }
                    Text(
                        p.body.replace("\n", " "),
                        style = DsType.xs,
                        color = ds.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (p.id == store.sessionPresetId) {
                    Text("使用中", style = DsType.xs, color = ds.accent)
                }
                if (!p.builtin) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "删除",
                        style = DsType.xs,
                        color = ds.danger,
                        modifier = Modifier.clickable {
                            store.removePreset(p.id)
                            if (editingId == p.id) {
                                editingId = ""
                                formName = ""
                                formBody = ""
                            }
                        },
                    )
                }
            }
            if (i != store.presets.lastIndex) RowDivider()
        }
    }

    SectionLabel(if (editingId.isEmpty()) "新建预设" else "编辑预设")
    Group {
        Column(modifier = Modifier.padding(16.dp)) {
            FieldBox(formName, { formName = it }, "名称")
            Spacer(Modifier.height(10.dp))
            FieldBox(formBody, { formBody = it }, "提示词正文", minHeight = 88.dp)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editingId.isEmpty()) "添加" else "保存修改",
                    style = DsType.bodySmall,
                    color = ds.accent,
                    modifier = Modifier.clickable {
                        val n = formName.trim()
                        val b = formBody.trim()
                        if (n.isNotEmpty() && b.isNotEmpty()) {
                            if (editingId.isEmpty()) {
                                store.addPreset(PromptPreset("p-" + System.currentTimeMillis(), n, b))
                            } else {
                                store.presets.firstOrNull { it.id == editingId }
                                    ?.let { store.updatePreset(it.copy(name = n, body = b)) }
                            }
                            formName = ""
                            formBody = ""
                            editingId = ""
                        }
                    },
                )
                Spacer(Modifier.weight(1f))
                if (editingId.isNotEmpty()) {
                    Text(
                        "取消",
                        style = DsType.bodySmall,
                        color = ds.textTertiary,
                        modifier = Modifier.clickable {
                            editingId = ""
                            formName = ""
                            formBody = ""
                        },
                    )
                }
            }
        }
    }

    SectionLabel("说明")
    Text(
        "选中的预设只作用于当前会话，优先级高于全局系统提示词。",
        style = DsType.xs,
        color = ds.textTertiary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

// ---------------------------------------------------------------------- 组件

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = DsType.xs,
        color = LocalDs.current.textTertiary,
        modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LocalDs.current.surface),
        content = content,
    )
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(LocalDs.current.borderThin)
    )
}

@Composable
private fun NavRow(icon: (@Composable (Color) -> Unit)?, label: String, value: String, onClick: () -> Unit) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            icon(ds.text)
            Spacer(Modifier.width(14.dp))
        }
        Text(label, style = DsType.body.copy(fontSize = 15.sp), color = ds.text)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = DsType.bodySmall,
            color = ds.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp),
        )
        Spacer(Modifier.width(6.dp))
        IcChevronRight(size = 14.dp, tint = ds.textTertiary)
    }
}

@Composable
private fun SwitchRow(icon: (@Composable (Color) -> Unit)?, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            icon(ds.text)
            Spacer(Modifier.width(14.dp))
        }
        Text(label, style = DsType.body.copy(fontSize = 15.sp), color = ds.text)
        Spacer(Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ds.contrastLabel,
                checkedTrackColor = ds.accent,
                uncheckedThumbColor = ds.textTertiary,
                uncheckedTrackColor = ds.surfaceHigh,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun ProviderChip(label: String, active: Boolean, onClick: () -> Unit) {
    val ds = LocalDs.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) ds.accentSoft else ds.surfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            style = DsType.xs.copy(fontSize = 13.sp),
            color = if (active) ds.accent else ds.textSecondary,
        )
    }
}

@Composable
private fun FieldBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    minHeight: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val ds = LocalDs.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ds.surfaceHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
            textStyle = DsType.bodySmall.copy(color = ds.text, lineHeight = 22.sp),
            cursorBrush = SolidColor(ds.accent),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(placeholder, style = DsType.bodySmall, color = ds.textTertiary)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun EditDialog(
    title: String,
    initial: String,
    secret: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val ds = LocalDs.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ds.surfaceHigh,
        title = { Text(title, style = DsType.title) },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ds.surface)
                    .padding(12.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = DsType.bodySmall.copy(color = ds.text),
                    cursorBrush = SolidColor(ds.accent),
                    singleLine = !secret,
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
