<p align="center">
  <img src="design/Glance-Launcher.png" width="128" height="128" alt="Glenten 应用图标">
</p>

<h1 align="center">Glenten</h1>

<p align="center">
  <b>v1.5</b> · 极简 Android 待机时钟应用 · Jetpack Compose
</p>

<p align="center">
  <b>简体中文</b> · <a href="README.en.md">English</a>
</p>

<p align="center">
  <img src="design/Glance-Landscape.png" width="760" alt="Glenten 界面预览">
</p>

## 简介

Glenten 是一款 Android 待机时钟应用：打开即进入全屏表盘，适配横竖屏，支持简体中文、English 与日本語（跟随系统语言，也可在系统设置中为应用单独指定语言）。

**安装提示**　从 v1.2 起，GitHub Release 使用专用发布签名。包名仍为 `dev.standplay.preview`，仅同签名版本可直接覆盖更新。已安装调试签名版时，请先妥善保存需要保留的本机数据，卸载会清除应用私有数据。

## 快速使用

| 操作 | 结果 |
| --- | --- |
| 首次打开 | 轻触预览、切换表盘、打开设置并选择界面模式。可跳过或从「关于 Glenten」重新体验 |
| 首页左右滑 | 在表盘与相册页之间循环切换，自动记住当前选择 |
| 拖动底部小横条 | 可连续预览多页，松手停在最近一页。最右侧为相册。静置 3 秒自动隐藏，轻触屏幕唤回 |
| 首页上滑 | 进入设置中选择的上滑组件（默认天气），可选股市、今日饮水、本机电量、设备电量、录音机；下滑返回 |
| 首页下滑 | 进入音乐播放页；上滑返回 |
| 长按表盘 | 弧形光带自下而上展开样式选择器，横滑选择、点击使用、右上角齿轮打开设置、上滑删除当前样式 |
| 长按相册 | 进入「图片背景」独立编辑器 |
| 设置 → 小组件 | 进入股市、喝水、本机电量、设备电量、录音机页面，上下滑动返回 |

## 表盘

内置 19 套表盘和全屏相册，适配横竖屏。原有的数字时钟、指针个性、日期头像、今日日程、叠印月历、全屏表盘、城市路牌、双栏月历、深海蓝、暗夜红保留原有顺序。双栏版式可分别指定横屏左右两栏或竖屏上下两栏的内容。默认保持屏幕常亮，22:00 至 07:00 将应用窗口亮度调暗至 9%，日间和夜间分别记住选中的表盘，进入编辑器时恢复系统亮度。

另有 8 套实时绘制的动态表盘，依次为流彩笔触、霞光、彩虹飘带、霓虹流体、点阵光影、光晕翻分、暮色寄语和棱镜表盘。长按进入「自定义」，可单独关闭背景动画或切换英文与本地日期。彩虹飘带和点阵光影在有天气数据时显示气温。Android 13 及以上使用实时着色器，旧版使用 Canvas 简化动效。样式库缩略图保持静止。

相册数字、霞光胶囊、霓虹流体数字卡、点阵光影面板与棱镜表盘使用 [AndroidLiquidGlass](third-party/android-liquid-glass/README.md)。Android 13 及以上支持折射，Android 12 保留模糊和高光，更早系统使用简化外观。

## 样式编辑

编辑器提供 样式 / 颜色 / 字体 / 控件 四个分页，修改后点对勾保存、点叉放弃，每个样式单独保存。

- 七种字体包括粗黑（Archivo Black）、衬线（DM Serif Display）、窄体（Barlow Condensed）、等宽、细体、数码和无衬线。内置字库随包附带 OFL 许可。
- 设置、编辑器等界面的中日韩文字默认使用系统字体，英文和数字沿用 Google Sans Flex。表盘与相册保留各自选定的样式字体。
- 颜色：十套内置配色；背景、文字、强调色均可通过调色盘（色板、色相条与常用色块）自定义，无需手输色值。
- 控件：12/24 小时制、秒数/秒针、日期、本机电量、名字、头像（系统选图并持久授权）、今日安排、欢迎语、站号、方向图标等，随版式显示。
- 添加样式：样式选择器底部「使用此样式」旁提供「添加样式」按钮，打开样式库后可自由选择：未添加的样式点击即加入预览廊并定位，已添加的样式点击直接跳转。
- 删除与恢复：在样式选择器中上滑当前样式可删除（至少保留一个），可在「添加样式」中随时加回，设置中也可一键恢复全部已删除样式。

## 视频时钟

相册左侧是「视频时钟」。长按打开编辑器，选择「自定义」→「样式」→「导入视频」。选择系统能解码且时长严格小于 15 秒的本地视频，确认预览后点对勾。视频静音循环播放，关闭「动态背景」后显示首帧。请保留源文件。

## 图片背景（相册）

长按相册进入独立编辑器：左侧实时预览，右侧可滚动设置。

- 图片：通过系统文件选择器选图并申请持久 URI 访问权限，可随时切回内置冰川图片。
- 选择实况照片原图后，检测到内嵌视频即可开关「播放实况」。照片与视频分开保存时可用「配对实况视频」手动关联短片。
- 七种字体均可实时预览。
- 可用调色盘调整玻璃数字的颜色。
- 位置：右下、左下、右上、左上、居中五档。
- 支持恢复默认样式、保存与取消；取消不写入任何修改。

## 设置

横屏采用分类与内容双栏，竖屏提供逐级导航。

- 「显示与外观」提供跟随系统、白天和黑暗模式，影响引导、编辑器与设置。表盘保留独立配色。屏幕常亮和夜间调暗仍可单独开关。
- 音乐与通知：通知使用权、全屏通知、预览通知动画、发送者与正文、前台请求隐藏系统横幅。
- 小组件：预览天气动效，直达天气、股市、今日饮水、本机电量、设备电量、录音机页面。
- 「表盘与背景」可恢复已删除的样式或打开相册。
- 「关于 Glenten」显示版本、项目地址和引导入口，提供「检查更新」（读取 GitHub 最新 Release 并引导下载安装）与「查看官网」（glenten.pages.dev，无法访问时显示错误图标提示），以及「开源项目与许可」页面：可按库、字体、数据筛选与搜索，点按条目查看说明、链接及完整许可证文本。

## 音乐与通知

在播放页或设置中授权系统通知使用权后，Glenten 通过 Android 媒体会话展示封面、曲目信息与播放控制。播放时进度条为 Material 波浪形态，暂停时收平；封面切换时下一首从右向左、上一首从左向右翻页，背景随封面取色。音乐由原应用播放，不支持定位的会话禁用拖动。

前台通知按两阶段动效展示：先在虚化背景中央显示来源，再将图标缩小移向左侧并展示正文，约 3.5 秒后可点按收起，原通知保留在系统通知栏。锁屏、持续服务、媒体、通知分组摘要、来电、闹钟及低重要性通知不进入动效。不记录消息历史，不上传通知或媒体数据。设置中可分别关闭全屏通知、发送者与正文、前台系统横幅抑制请求，并可预览通知动效。

## 天气

首次进入天气页需授权大致位置（仅前台）。授权后每 15 分钟刷新一次，天气页右下角可手动刷新；定位采用最近位置分级缓存（10 分钟内视为新鲜，最长采用 6 小时内的结果）并并行请求融合定位与网络定位。数据来自 [Open-Meteo](https://open-meteo.com/)（[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)，非商业免费接口），展示当前气温、天气代码对应的晴、雨、雪、雾、多云等十种动效、昼夜标记与五天预报。设置中可离线预览天气动效。

## 小组件

- 上滑组件：在「设置 → 小组件」选择首页上滑时打开的小组件，默认天气，可改为股市、今日饮水、本机电量、设备电量或录音机。
- 本机电量：与其他小组件统一的环形进度样式，使用当前表盘配色与字体显示状态、超大百分比与状态说明，数据来自系统电池广播。
- 股市：腾讯证券分钟数据，可输入代码切换，每分钟刷新（接口未经稳定性保证）。
- 饮水：按日期本地记录，支持 +250、自定义、目标、撤销与七日记录。
- 设备电量：通过蓝牙 Classic / GATT / BLE 读取已连接设备电量，未上报时显示未知，不伪造数据。
- 录音机：AAC / M4A 录音，支持暂停、继续、停止保存、列表回放与导出；仅前台录音，离页或退后台自动保存，文件保存在本机。

## 权限与隐私

- `INTERNET`：获取天气与股市数据。
- `ACCESS_COARSE_LOCATION`：仅前台大致位置，用于当地天气。
- `RECORD_AUDIO`：仅录音机使用。
- `BLUETOOTH` / `BLUETOOTH_CONNECT`：读取蓝牙设备电量。
- `REQUEST_INSTALL_PACKAGES`：仅用于应用内下载并安装 Glenten 更新包。
- 通知使用权（Notification Listener）：连接系统媒体会话并展示新通知动效。

消息与通知只在前台显示，不保存、不上传；饮水记录与录音只保存在本机。

## 开源许可

Glenten 以 [MIT 许可证](LICENSE) 开源。

## 工程与构建

构建环境：Android SDK 37.1、Gradle 9.6.0、Android Studio JBR。

```powershell
# 默认构建（COUI，API 31+）：APK、单元测试、Lint
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# 构建未签名的 R8 优化包
.\gradlew.bat :app:assembleRelease

# 发布者使用本机 Windows 签名配置签名并校验证书（PowerShell 7）
.\scripts\sign-release.ps1

# 可选的调试签名 R8 包，仅供本地覆盖验证
.\gradlew.bat -PtestSigning :app:assembleRelease

# 使用独立测试包验证视频与实况播放，测试时需解锁手机
.\gradlew.bat -PisolatedTest :app:connectedDebugAndroidTest

# Android 8.0+ 兼容构建（legacy UI）
.\gradlew.bat -PlegacyUi :app:assembleDebug
```

调试 APK 输出于 `app/build/outputs/apk/debug/app-debug.apk`。未签名的 R8 包输出于 `app/build/outputs/apk/release/app-release-unsigned.apk`。发布脚本从本机读取签名配置，并将正式包、校验文件与仅供本地排查的映射文件写到 `build/releases/v<版本号>/`。请勿提交签名材料。

[Compose 预览](app/src/main/java/dev/standplay/StandPlayPreviews.kt) · [启动图标](design/Glance-Launcher.png) · [单色主题预览](design/Glance-Themed.png) · [Google Play 方图](design/Glance-PlayStore.png) · [界面预览](design/Glance-Landscape.png) · [播放页设计](design/Glance-Player.png)

启动图标使用 108 dp 画布，关键图形位于中心 66 dp 安全区内；前景、背景与单色层均为原生矢量资源，桌面掩模由系统提供。可在 Windows 上运行 [render-icon.ps1](design/render-icon.ps1) 重新导出预览与商店图。[Android 自适应图标规范](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive) · [Google Play 图标规范](https://developer.android.com/distribute/google-play/resources/icon-design-specifications)
