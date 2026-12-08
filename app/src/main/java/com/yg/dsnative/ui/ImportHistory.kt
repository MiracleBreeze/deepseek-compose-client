package com.yg.dsnative.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.yg.dsnative.vm.ChatViewModel

/**
 * 「导入历史」的结果弹窗。导入过程与结果状态都放在 ChatViewModel 里，
 * 这里只负责展示，从任何入口触发导入后都由这里统一弹出。
 */
@Composable
fun ImportHistoryDialog(vm: ChatViewModel) {
    val ds = LocalDs.current

    if (vm.importing) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = ds.surfaceHigh,
            title = { Text("导入历史", style = DsType.title, color = ds.text) },
            text = { Text("正在解析并导入，请稍候…", style = DsType.bodySmall, color = ds.textSecondary) },
            confirmButton = {},
        )
        return
    }

    val msg = vm.importMessage ?: return
    AlertDialog(
        onDismissRequest = { vm.dismissImport() },
        containerColor = ds.surfaceHigh,
        title = { Text("导入历史", style = DsType.title, color = ds.text) },
        text = { Text(msg, style = DsType.bodySmall, color = ds.textSecondary) },
        confirmButton = {
            TextButton(onClick = { vm.dismissImport() }) { Text("好") }
        },
        dismissButton = {
            if (vm.importOfferOverwrite) {
                TextButton(onClick = { vm.overwriteImport() }) { Text("覆盖导入") }
            }
        },
    )
}
