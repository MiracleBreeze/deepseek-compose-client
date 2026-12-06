package com.yg.dsnative.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.content.FileProvider
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.dsnative.R
import com.yg.dsnative.data.Effort
import com.yg.dsnative.ui.anim.PulsatingDots
import com.yg.dsnative.ui.anim.RingGlyph
import com.yg.dsnative.ui.anim.ShimmerLabel
import com.yg.dsnative.ui.anim.ThinkRing
import com.yg.dsnative.ui.icons.IcBellOff
import com.yg.dsnative.ui.icons.IcChevronDown
import com.yg.dsnative.ui.icons.IcClose
import com.yg.dsnative.ui.icons.IcCopy
import com.yg.dsnative.ui.icons.IcGlobe
import com.yg.dsnative.ui.icons.IcListBlock
import com.yg.dsnative.ui.icons.IcMenu
import com.yg.dsnative.ui.icons.IcPlus
import com.yg.dsnative.ui.icons.IcPlusCircle
import com.yg.dsnative.ui.icons.IcRefresh
import com.yg.dsnative.ui.icons.IcSendArrow
import com.yg.dsnative.ui.icons.IcShare
import com.yg.dsnative.ui.icons.IcSliders
import com.yg.dsnative.ui.icons.IcSpeaker
import com.yg.dsnative.ui.icons.IcThumbDown
import com.yg.dsnative.ui.icons.IcThumbUp
import com.yg.dsnative.ui.icons.IcVoice
import com.yg.dsnative.vm.ChatViewModel
import com.yg.dsnative.vm.UiMessage
import kotlinx.coroutines.delay

private val CONTENT_MAX = 646.dp
private val SIDEBAR_W = 286.dp

@Composable
fun ChatScreen(vm: ChatViewModel, onOpenSettings: () -> Unit) {
    val ds = LocalDs.current
    val ctx = LocalContext.current
    val wide = LocalConfiguration.current.screenWidthDp >= 700
    var sidebarOpen by remember { mutableStateOf(true) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.attach(ctx, it) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.attach(ctx, it) }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ds.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (wide && sidebarOpen) {
            Sidebar(vm = vm, width = SIDEBAR_W, onOpenSettings = onOpenSettings)
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(ds.borderThin))
        }
        ChatPane(
            vm = vm,
            wide = wide,
            onToggleSidebar = { sidebarOpen = !sidebarOpen },
            onOpenSettings = onOpenSettings,
            onPickImage = { imagePicker.launch("image/*") },
            onPickFile = { filePicker.launch("*/*") },
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

// ---------------------------------------------------------------------- 主区

@Composable
private fun ChatPane(
    vm: ChatViewModel,
    wide: Boolean,
    onToggleSidebar: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    val msgs = vm.messages
    val listState = rememberLazyListState()

    Column(modifier = modifier) {
        TopBar(
            title = vm.currentTitle,
            showHamburger = wide,
            showSettings = !wide,
            onHamburger = onToggleSidebar,
            onSettings = onOpenSettings,
            onNewChat = { vm.newChat() },
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(ds.borderStrong))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (msgs.isEmpty()) {
                EmptyState()
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                ) {
                    items(msgs.asReversed(), key = { it.id }) { m ->
                        MessageRow(
                            m = m,
                            newest = m.id == msgs.lastOrNull()?.id,
                            onToggleReasoning = { vm.toggleReasoning(m.id) },
                            onRegenerate = { vm.regenerate() },
                        )
                    }
                }
            }
        }

        ComposerArea(vm = vm, onPickImage = onPickImage, onPickFile = onPickFile)
    }
}

@Composable
private fun TopBar(
    title: String,
    showHamburger: Boolean,
    showSettings: Boolean,
    onHamburger: () -> Unit,
    onSettings: () -> Unit,
    onNewChat: () -> Unit,
) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showHamburger) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onHamburger),
                contentAlignment = Alignment.Center,
            ) { IcMenu(size = 19.dp, tint = ds.text) }
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = DsType.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
            color = ds.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (showSettings) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) { IcSliders(size = 19.dp, tint = ds.text) }
        }
        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).clickable { vm_noop() },
            contentAlignment = Alignment.Center,
        ) { IcBellOff(size = 19.dp, tint = ds.text) }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onNewChat),
            contentAlignment = Alignment.Center,
        ) { IcPlusCircle(size = 30.dp, tint = ds.text) }
    }
}

private fun vm_noop() = Unit

// ---------------------------------------------------------------------- 空态

@Composable
private fun EmptyState() {
    val ds = LocalDs.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.ds_logo),
            contentDescription = null,
            modifier = Modifier.size(width = 26.dp, height = 19.dp),
        )
        Spacer(Modifier.height(15.dp))
        Text(
            text = "你好，我能帮什么忙吗？",
            style = DsType.body.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
            color = ds.text,
        )
    }
}

// ---------------------------------------------------------------------- 消息

@Composable
private fun MessageRow(
    m: UiMessage,
    newest: Boolean,
    onToggleReasoning: () -> Unit,
    onRegenerate: () -> Unit,
) {
    var appeared by remember(m.id) { mutableStateOf(!newest) }
    val alpha by animateFloatAsState(if (appeared) 1f else 0f, tween(240), label = "a")
    val ty by animateFloatAsState(
        if (appeared) 0f else 14f,
        tween(240, easing = FastOutSlowInEasing),
        label = "ty",
    )
    LaunchedEffect(m.id) { appeared = true }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = ty
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = CONTENT_MAX).fillMaxWidth()) {
            if (m.role == "user") UserBubble(m) else AssistantBlock(m, onToggleReasoning, onRegenerate)
        }
    }
}

@Composable
private fun UserBubble(m: UiMessage) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 48.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(ds.userBubble)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.End,
        ) {
            val images = m.attachments.filter { it.isImage && it.thumb != null }
            if (images.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    images.take(3).forEach { a ->
                        Image(
                            bitmap = a.thumb!!,
                            contentDescription = a.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    }
                }
                if (m.text.isNotBlank()) Spacer(Modifier.height(6.dp))
            }
            m.attachments.filter { !it.isImage }.forEach { f ->
                Text(
                    text = "📄 ${f.name}",
                    style = DsType.xs,
                    color = ds.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (m.text.isNotBlank()) {
                Text(
                    text = m.text,
                    style = DsType.body.copy(lineHeight = 24.sp),
                    color = ds.text,
                )
            }
        }
    }
}

@Composable
private fun AssistantBlock(m: UiMessage, onToggleReasoning: () -> Unit, onRegenerate: () -> Unit) {
    val ds = LocalDs.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp)
    ) {
        if (m.reasoning.isNotBlank()) {
            ReasoningPanel(m, onToggleReasoning)
            Spacer(Modifier.height(8.dp))
        }

        if (m.searching != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ThinkRing(size = 12.dp, color = ds.textTertiary)
                Spacer(Modifier.width(7.dp))
                Text(m.searching, style = DsType.xs, color = ds.textTertiary)
            }
            Spacer(Modifier.height(6.dp))
        }

        if (m.text.isNotBlank()) {
            MarkdownBody(source = m.text)
        } else if (m.streaming) {
            PulsatingDots(color = ds.textTertiary)
        }

        if (m.error != null) {
            Spacer(Modifier.height(6.dp))
            Text(m.error, style = DsType.bodySmall, color = ds.danger)
        }

        if (m.sources.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column {
                Text("参考来源", style = DsType.xs, color = ds.textTertiary)
                Spacer(Modifier.height(6.dp))
                m.sources.take(6).forEachIndexed { i, s ->
                    Text(
                        text = "${i + 1}. ${s.title}",
                        style = DsType.xs,
                        color = ds.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    )
                }
            }
        }

        if (!m.streaming && m.text.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            ActionBar(text = m.text, onRegenerate = onRegenerate)
        }
    }
}

@Composable
private fun ActionBar(text: String, onRegenerate: () -> Unit) {
    val ds = LocalDs.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var liked by remember(text) { mutableIntStateOf(0) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 复制出来是纯文本，不带 Markdown 标记
        ActionIcon("复制") { clipboard.setText(AnnotatedString(markdownToPlain(text))) }
        ActionIcon("有帮助", active = liked == 1) { liked = if (liked == 1) 0 else 1 }
        ActionIcon("没帮助", active = liked == 2) { liked = if (liked == 2) 0 else 2 }
        ActionIcon("朗读") { }
        ActionIcon("分享") {
            runCatching {
                val dark = ds.bg.luminance() < 0.5f
                val file = ShareCard.render(
                    ctx = ctx,
                    markdown = text,
                    dark = dark,
                    accent = ds.accent.toArgb(),
                    textColor = ds.text.toArgb(),
                    subColor = ds.textTertiary.toArgb(),
                )
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(
                    Intent.createChooser(send, "分享回答").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        ActionIcon("更多") { }
        Spacer(Modifier.weight(1f))
        ActionIcon("重新生成", onClick = onRegenerate)
    }
}

@Composable
private fun ActionIcon(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val tint = if (active) ds.accent else ds.textTertiary
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (label) {
            "复制" -> IcCopy(size = 16.dp, tint = tint)
            "有帮助" -> IcThumbUp(size = 16.dp, tint = tint)
            "没帮助" -> IcThumbDown(size = 16.dp, tint = tint)
            "朗读" -> IcSpeaker(size = 16.dp, tint = tint)
            "分享" -> IcShare(size = 16.dp, tint = tint)
            "更多" -> IcListBlock(size = 16.dp, tint = tint)
            else -> IcRefresh(size = 16.dp, tint = tint)
        }
    }
}

@Composable
private fun ReasoningPanel(m: UiMessage, onToggle: () -> Unit) {
    val ds = LocalDs.current
    val seconds = ((if (m.reasoningMs > 0) m.reasoningMs else 1_000L) / 1000L).coerceAtLeast(1L)

    Column(modifier = Modifier.fillMaxWidth().animateContentSize(spring(stiffness = 420f))) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (m.streaming && m.text.isEmpty()) {
                ThinkRing(size = 13.dp, color = ds.textTertiary)
                Spacer(Modifier.width(6.dp))
                ShimmerLabel(text = "正在思考", style = DsType.xs)
            } else {
                Text(
                    text = "已思考（用时 $seconds 秒）",
                    style = DsType.xs.copy(fontSize = 13.5.sp),
                    color = ds.textTertiary,
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (m.reasoningOpen) 180f else 0f
                    }
                ) { IcChevronDown(size = 13.dp, tint = ds.textTertiary) }
            }
        }
        AnimatedVisibility(
            visible = m.reasoningOpen,
            enter = fadeIn(tween(180)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut(tween(120)) + shrinkVertically(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
            ),
        ) {
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(top = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(ds.borderStrong)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = m.reasoning,
                    style = DsType.bodySmall.copy(lineHeight = 22.sp),
                    color = ds.textTertiary,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------- 输入区

@Composable
private fun ComposerArea(
    vm: ChatViewModel,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
) {
    val ds = LocalDs.current
    var attachMenu by remember { mutableStateOf(false) }
    var effortMenu by remember { mutableStateOf(false) }
    val canSend = (vm.input.isNotBlank() || vm.pending.isNotEmpty()) && !vm.busy
    val sendScale by animateFloatAsState(if (canSend) 1f else 0.9f, tween(140), label = "s")

    LaunchedEffect(vm.toast) {
        if (vm.toast != null) {
            delay(2600)
            vm.toast = null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = CONTENT_MAX).fillMaxWidth()) {

            if (vm.store.advancedEnabled && vm.store.presets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    vm.store.presets.forEach { p ->
                        Chip(p.name, active = p.id == vm.store.sessionPresetId) {
                            vm.store.setSessionPreset(p.id)
                        }
                    }
                }
            }

            if (vm.pending.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    vm.pending.forEach { a ->
                        Box(modifier = Modifier.size(56.dp)) {
                            if (a.isImage && a.thumb != null) {
                                Image(
                                    bitmap = a.thumb!!,
                                    contentDescription = a.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ds.surface)
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        a.name,
                                        style = DsType.xs.copy(fontSize = 9.sp),
                                        color = ds.textSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(17.dp)
                                    .clip(CircleShape)
                                    .background(ds.scrim)
                                    .clickable { vm.removePending(a.id) },
                                contentAlignment = Alignment.Center,
                            ) { IcClose(size = 9.dp, tint = Color.White) }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(ds.input)
                    .border(1.dp, ds.border, RoundedCornerShape(20.dp))
                    .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 10.dp)
            ) {
                BasicTextField(
                    value = vm.input,
                    onValueChange = { vm.input = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp, max = 168.dp),
                    textStyle = DsType.body.copy(color = ds.text, lineHeight = 24.sp),
                    cursorBrush = SolidColor(ds.accent),
                    maxLines = 6,
                    decorationBox = { inner ->
                        Box {
                            if (vm.input.isEmpty()) {
                                Text("发消息或按住说话", style = DsType.body, color = ds.textTertiary)
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Chip(
                            label = if (vm.store.effort == Effort.OFF) "深度思考"
                            else "深度思考 · ${vm.store.effort.short}",
                            active = vm.store.effort.isThinking,
                            icon = {
                                if (vm.store.effort.isThinking) {
                                    ThinkRing(size = 12.dp, color = ds.accent)
                                } else {
                                    RingGlyph(size = 12.dp, tint = ds.textSecondary)
                                }
                            },
                        ) { effortMenu = true }
                        DropdownMenu(expanded = effortMenu, onDismissRequest = { effortMenu = false }) {
                            Effort.entries.forEach { e ->
                                DropdownMenuItem(
                                    text = { Text(e.label, style = DsType.bodySmall, color = ds.text) },
                                    onClick = {
                                        vm.store.saveEffort(e)
                                        effortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Chip(
                        label = "智能搜索",
                        active = vm.store.webSearch,
                        icon = {
                            IcGlobe(
                                size = 15.dp,
                                tint = if (vm.store.webSearch) ds.accent else ds.textSecondary,
                            )
                        },
                    ) { vm.store.saveWebSearch(!vm.store.webSearch) }

                    Spacer(Modifier.weight(1f))

                    Box {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { attachMenu = true },
                            contentAlignment = Alignment.Center,
                        ) { IcPlusCircle(size = 30.dp, tint = ds.text) }
                        DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("图片", style = DsType.bodySmall, color = ds.text) },
                                onClick = {
                                    attachMenu = false
                                    onPickImage()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("文件", style = DsType.bodySmall, color = ds.text) },
                                onClick = {
                                    attachMenu = false
                                    onPickFile()
                                },
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer { scaleX = sendScale; scaleY = sendScale }
                            .clip(CircleShape)
                            .background(if (canSend || vm.busy) ds.contrastFill else Color.Transparent)
                            .clickable {
                                when {
                                    vm.busy -> vm.stop()
                                    canSend -> vm.send()
                                    else -> vm.toast = "语音输入还没做"
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            vm.busy -> Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ds.contrastLabel)
                            )

                            canSend -> IcSendArrow(size = 16.dp, tint = ds.contrastLabel)
                            else -> IcVoice(size = 17.dp, tint = ds.text)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = vm.toast ?: "回答由 AI 生成，仅供参考",
                style = DsType.xs.copy(fontSize = 12.sp),
                color = if (vm.toast != null) ds.danger else ds.textCaption,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun Chip(
    label: String,
    active: Boolean,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ds.accentSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = DsType.xs.copy(fontSize = 13.sp),
            color = if (active) ds.accent else ds.textSecondary,
        )
    }
}
