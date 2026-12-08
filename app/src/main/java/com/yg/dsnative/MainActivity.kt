package com.yg.dsnative

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yg.dsnative.ui.ChatScreen
import com.yg.dsnative.ui.DsTheme
import com.yg.dsnative.ui.ImportHistoryDialog
import com.yg.dsnative.ui.LocalDs
import com.yg.dsnative.ui.SettingsScreen
import com.yg.dsnative.vm.ChatViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ChatViewModel = viewModel()
            val systemDark = isSystemInDarkTheme()
            val dark = when (vm.store.darkMode) {
                1 -> false
                2 -> true
                else -> systemDark
            }
            DsTheme(dark = dark) {
                var showSettings by remember { mutableStateOf(false) }
                // 调试入口：adb 直接带一条 prompt 启动，方便在真机上验证流式与渲染。
                LaunchedEffect(Unit) {
                    if (BuildConfig.DEBUG) {
                        val img = intent?.getStringExtra("ds_image")
                        val prompt = intent?.getStringExtra("ds_prompt").orEmpty()
                        if (img != null) {
                            vm.attachFile(
                                java.io.File(img),
                                andSend = prompt.isNotBlank(),
                                prompt = prompt,
                            )
                        } else if (prompt.isNotBlank()) {
                            vm.input = prompt
                            vm.send()
                        }
                    }
                }
                Surface(modifier = Modifier.fillMaxSize(), color = LocalDs.current.bg) {
                    ChatScreen(vm = vm, onOpenSettings = { showSettings = true })
                    if (showSettings) {
                        SettingsScreen(vm = vm, onClose = { showSettings = false })
                    }
                    ImportHistoryDialog(vm = vm)
                }
            }
        }
    }
}
