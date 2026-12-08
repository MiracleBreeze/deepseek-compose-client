# DeepSeek 原生 Android 客户端

用 **Jetpack Compose** 从零复刻 DeepSeek 官方 App 的界面与交互，接口层同时支持 **三种协议**，
可以接 DeepSeek 官方 API、自建网关，或任意 OpenAI 兼容服务。

不是 WebView 套壳，也不是 React 打包——全部是原生 Compose，滚动、动画、文字排版都走 Android 自己的渲染管线。

<p align="center">
  <img src="docs/compare.png" width="880" alt="左：本项目　右：官方 App 2.10.1">
</p>

<p align="center"><sub>左：本项目　右：官方 App 2.10.1（同分辨率同状态对比）</sub></p>

---

## 截图

| 首页 | 对话 |
| --- | --- |
| ![首页](docs/home.png) | ![对话](docs/chat.png) |

| 设置 | 分享卡片 |
| --- | --- |
| ![设置](docs/settings.png) | ![分享](docs/share-card.png) |

---

## 功能

### 界面

- **双栏布局**：≥700dp 宽屏自动出 286dp 历史侧栏；窄屏退化成单列，顶栏汉堡键切换
- **设置整页**：返回圆钮 + 居中标题 + 「账户 / 应用 / 联网 / 关于」分组卡片，和官方同一套语法
- **图标全部手绘**：14 个 Canvas 细线图标（线宽 = 0.082 × 尺寸，圆头圆角），不用 Material 的实心图标
- **思考块**：`已思考（用时 N 秒）` 折叠行，展开后正文左侧带 1px 竖线，弹簧动画展开
- **Markdown**：标题 / 列表 / 引用 / 分隔线 / 行内代码 / 代码块 / 粗斜体删除线 / 链接
- **深色浅色**：跟随系统，或手动固定

### 会话

- 多会话持久化（`files/sessions.json`，含附件 base64）
- **导入历史**：读取 DeepSeek 官方导出的 zip（`user.json` + `chat_session_index.json` + 会话 JSON），把 `REQUEST/RESPONSE/THINKING` 片段还原成正文与思考块；入口在「设置 → 数据 → 导入历史」，侧栏空状态也可直接导入；同名会话可跳过或覆盖
- 分组：置顶 / 今天 / 昨天 / 30 天内 / 更早
- 搜索标题与正文、长按置顶 / 重命名 / 删除
- 流式输出、中断生成、重新生成

### 接口

- 三种协议：DeepSeek 原生（Anthropic 消息格式）/ OpenAI Chat Completions / OpenAI Responses
- 思考强度六档：关闭 / 默认 / 低 / 中 / 高 / 最高，按协议映射到 `thinking.budget_tokens` 或 `reasoning_effort`
- 供应商可增删改：名称、协议、Base URL、API Key 各自独立
- 一键拉取 `/models`（实测拿到过 66 个），也可手动添加任意模型 ID
- 联网搜索：DeepSeek 走服务端 `web_search` 工具，OpenAI 协议走客户端 Exa 检索 + 最多 3 轮工具循环

### 附件与分享

- 图片：解码 → 长边压到 1568 → JPEG 85 → base64，按协议翻成 `image_url` / `image.source` / `input_image`
- 文本文件：读成字符串，作为 fenced code 拼进正文
- **复制去标记**：剪贴板里是纯文本，不含 `**`、`#`、反引号
- **分享出图**：离屏 `StaticLayout` 渲染整条回答成 PNG（不截屏，多长都完整），走 FileProvider + 系统分享面板

### 提示词

10 个内置预设（官方文风 / 中文思考 / 翻译 / 润色 / 代码审查 / 代码解释 / 总结提炼 / 写作 / SQL 助手 / 学习教练），
支持新建、编辑、删除；选中后只作用于当前会话，优先级高于全局系统提示词。

---

## 快速开始

### 环境

- JDK 17（JDK 21/25 编译 Kotlin 没问题，但打包建议 17）
- Android SDK：`platforms/android-35` + `build-tools/34.0.0`
- 不需要 Android Studio，命令行即可

### 构建

```bash
git clone https://github.com/citie114514/deepseek-compose-client.git
cd deepseek-compose-client

# 指向你的 SDK
echo 'sdk.dir=/path/to/Android/Sdk' > local.properties

./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### 首次配置

打开 App → 左下角滑杆图标进设置 → **供应商与模型**：

1. 选一个供应商（默认「DeepSeek 官方」），填 API Key
2. 点「获取模型列表」，或手动输入模型 ID
3. 回到对话页，左下角切换模型，输入框上方 chip 调思考强度和联网搜索

> 仓库里没有硬编码任何 API Key。「自建网关（示例）」的地址是占位，改成你自己的。

---

## 三种协议

| 协议 | 端点 | 思考参数 | 联网搜索 |
| --- | --- | --- | --- |
| `deepseek` | `{base}/messages` | `thinking.budget_tokens` | 服务端 `web_search_20250305` 工具 |
| `openai` | `{base}/chat/completions` | `reasoning_effort` | 客户端 `web_search` 函数 + Exa 回灌，最多 3 轮 |
| `responses` | `{base}/responses` | `reasoning.effort` | 暂不注入工具 |

SSE 解析各自独立：`content_block_delta` / `choices[].delta` / `response.output_text.delta`。
思考与正文分两条流，UI 里是折叠块 + 正文。

---

## 设计取值

不是凭感觉调的。暗色值来自对官方 App 2.10.1 真机截图的**逐像素采样**，
亮色值来自官方 `chat-demo` 仓库里那套 `--dsw-*` design token。

| 语义 | 亮色 | 暗色 |
| --- | --- | --- |
| 页面底 | `#FFFFFF` | `#0F0F0F` |
| 输入框 / 气泡 | `#FFFFFF` | `#242424`（描边 `#333333`） |
| 品牌蓝 | `#3964FE` | `#679EFE` |
| 主文字 | `#0F1115` | `#F8F8F8` |
| 三级文字 | `#81858C` | `#8E9094` |
| 选中会话 | `#EDF3FE` | `#283142` |
| 顶栏分割线 | `rgba(0,0,0,.10)` | `#474849` |
| 侧栏 / 内容列 | 286dp / 646dp 居中 | 同左 |

正文 `16sp / 28sp`（行高 1.75），标题 `700 24/34`、`700 22/32`、`700 20/30`、`600 16/28`，
代码块 `13/22` 等宽。

---

## 项目结构

```
app/src/main/java/com/yg/dsnative/
├── MainActivity.kt          入口，edge-to-edge，调试用 prompt 注入
├── data/
│   ├── Models.kt            Provider / ProviderKind / Effort
│   ├── SettingsStore.kt     SharedPreferences + Compose State
│   ├── Attachments.kt       图片压缩 / 文本读取 / base64
│   ├── DeepSeekImporter.kt  DeepSeek 官方导出 zip 解析（导入历史）
│   └── PromptPreset.kt      内置预设
├── net/
│   ├── Api.kt               三协议 SSE 客户端
│   └── WebSearch.kt         Exa 检索
├── ui/
│   ├── Theme.kt             调色板与字号阶梯
│   ├── ChatScreen.kt        双栏主界面 / 消息 / 输入区
│   ├── Sidebar.kt           历史侧栏
│   ├── SettingsScreen.kt    整页设置（4 个子页）
│   ├── Markdown.kt          Markdown 解析渲染 + 纯文本转换
│   ├── ShareCard.kt         离屏渲染分享图
│   ├── ImportHistory.kt     导入历史的结果弹窗
│   ├── icons/Icons.kt       14 个手绘细线图标
│   └── anim/Indicators.kt   思考环 / 脉冲点 / 扫光 / 语音波形
└── vm/
    ├── ChatViewModel.kt     会话状态、流式归并、工具循环
    └── Sessions.kt          会话持久化与分组
```

---

## 实现笔记

踩过的坑，按坑的深浅排：

1. **`reverseLayout = true` 解决所有滚动补偿**。消息列表从底部生长，流式输出时底部天然钉住，
   不需要任何 `scrollToBottom` 之类的胶水代码。
2. **网关常把整段正文一次性推完**。靠「收到第二个 text delta 就收起思考块」的逻辑会失效，
   必须在流结束时兜底 `reasoningOpen = false`。
3. **Kotlin 编译器要写系统 temp**。沙箱里会因写不了 `kotlin-compiler-*.alive` 直接失败，
   解法是 `kotlin.compiler.execution.strategy=in-process` + 把 `TMP`/`TEMP` 指到工作区。
4. **`build-tools` 目录名必须是版本号**。有些 SDK 包解出来叫 `android-14`，AGP 认不出来，要改成 `34.0.0`。
5. **`JAVA_HOME` 在 Windows 上必须是 `C:\...` 形式**，MSYS 风格 `/c/...` 会让 `gradle.bat` 直接报无效目录。
6. **Material 图标不能直接用**。官方全是细线描边，Material 是实心填充，形状和笔重都不对，
   所以 `icons/Icons.kt` 里全部手绘。
7. **分享不能截屏**。回答比屏幕长就只能截到可见段，改成 `StaticLayout` 离屏排版整条内容再画到 Bitmap。

---

## 已验证

在 SHARK KLE-H0（Android 15，1920×1080 @250dpi 横屏）上实测通过：

- 启动 → 空态 → 发消息 → 流式输出（思考 + 正文逐字）→ 结束
- 思考块折叠/展开、Markdown 有序列表与段落、动作条 7 个图标
- 设置四个子页：供应商增删改、拉取 66 个模型、手动加模型、思考强度、高级参数、预设编辑
- 图片附件端到端：压 base64 → 网关视觉模型准确描述了截图内容
- 复制得到纯文本、分享生成 PNG 并拉起系统分享面板

## 未实现

- 朗读（TTS）、"更多" 菜单
- 语音输入
- Markdown 表格、脚注
- 消息级长按菜单（目前只有动作条）

---

## 声明

个人学习项目，非官方客户端。界面参考 DeepSeek 官方 App 与开源仓库 `deepseek-ai/chat-demo` 的设计取值，
鲸鱼图标取自官方 APK 的矢量资源，仅用于界面还原演示。商标与素材版权归杭州深度求索所有。

---

<details>
<summary>English</summary>

A native Android client for DeepSeek, built from scratch with Jetpack Compose — no WebView, no React.

Features: two-pane layout with conversation sidebar, three API protocols (DeepSeek native / OpenAI Chat
Completions / OpenAI Responses), six reasoning-effort levels, multi-provider management with model
discovery, image & text attachments, web search via server tool or client-side Exa, markdown-to-plain-text
copy, and off-screen rendered share cards.

Build: JDK 17 + Android SDK 35 + build-tools 34.0.0, then `./gradlew assembleDebug`.

Design tokens were pixel-sampled from the official app (dark) and taken from the official
`chat-demo` theme.css (light). Unofficial, for learning purposes.

</details>
