<div align="center">
  <img src="docs/banner.png" alt="随身麦克风 LoudMic" width="100%">
</div>

# 随身麦克风 · LoudMic

> 把手机变成蓝牙音箱的无线麦克风 —— 打开 App，点一下，直接说话，声音从蓝牙音箱出来。

[![Release](https://img.shields.io/github/v/release/openclawzhangchong/LoudMic?color=22D3A6&label=release)](https://github.com/openclawzhangchong/LoudMic/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#)
[![Dependencies](https://img.shields.io/badge/dependencies-none-3B82F6)](#)
[![License](https://img.shields.io/badge/license-MIT-8B5CF6)](LICENSE)

**[⬇️ 下载最新 APK](https://github.com/openclawzhangchong/LoudMic/releases/latest)**（`LoudMic-v1.0.apk`，约 30 KB）

## 界面预览

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-connected-stopped.png" width="250" alt="已连接蓝牙音箱 · 待机"><br>已连接蓝牙音箱 · 待机</td>
    <td align="center"><img src="docs/screenshots/02-running.png" width="250" alt="正在扩音 · 实时电平"><br>正在扩音 · 实时电平</td>
    <td align="center"><img src="docs/screenshots/03-no-bluetooth.png" width="250" alt="未检测到蓝牙音箱"><br>未检测到蓝牙音箱</td>
  </tr>
</table>

> **说明**：以上预览图由 `tools/make_previews.py` 按应用实际布局（`activity_main.xml`）的尺寸、间距、配色 1:1 渲染生成，渲染源文件在 `docs/preview/`。构建本项目的环境没有安卓真机或模拟器，因此不是实机截图；拿到真机后欢迎提 PR 替换为实机截图。

## 功能特性

- 🎤 **实时扩音**：手机麦克风采集（48 kHz / 单声道 / PCM 16-bit，20 ms 分块流转）并即时播放
- 🔊 **蓝牙音箱输出**：自动检测已连接的蓝牙音频设备，音频通过 `setPreferredDevice` 优先路由到蓝牙 A2DP 音箱；未连接时自动回退到手机扬声器，界面会显示**真实输出设备**
- 🎚 **麦克风增益**：1.0× ～ 4.0× 无级调节，带软限幅防止爆音
- 📊 **实时电平条**：32 段电平指示，接近削顶时自动变琥珀/红色
- 🔄 **设备热插拔**：通过 `AudioDeviceCallback` 监听音频设备变化，连接/断开蓝牙音箱时界面自动刷新
- 🎧 **音频焦点**：扩音期间申请音频焦点，其他音乐自动暂停；停止后释放
- 🪶 **轻量**：纯 Java + Android 系统 API，零第三方依赖，APK 约 30 KB
- 🔒 **克制**：只申请麦克风权限，无网络权限、无广告、无统计，全部逻辑在本地
- 📱 **系统要求**：Android 8.0（API 26）及以上

## 安装与使用

1. 在手机系统设置中连接好**蓝牙音箱**（确保「媒体音频」已开启）。
2. 下载 [Releases](https://github.com/openclawzhangchong/LoudMic/releases/latest) 中的 `LoudMic-v1.0.apk` 传到手机，点击安装（需允许「安装未知来源应用」）。
3. 打开「随身麦克风」，确认「输出设备」卡片显示你的蓝牙音箱名称。
4. 点「**开始扩音**」，首次会请求麦克风权限，允许即可。
5. 对着手机说话，音箱放音；面板上的电平条随音量跳动。再点「**停止扩音**」结束。

> 也可以关闭「优先使用蓝牙音箱」，强制用手机扬声器输出。

## 工作原理

```text
手机麦克风
   │  AudioRecord：AudioSource.MIC · 48 kHz · MONO · PCM16 · 每块 960 采样（20 ms）
   ▼
增益 / 限幅（1.0× ~ 4.0×）
   ▼
AudioTrack：USAGE_MEDIA · CONTENT_TYPE_SPEECH · PERFORMANCE_MODE_LOW_LATENCY · 缓冲 8192 B
   │  setPreferredDevice(BT A2DP 设备)；无蓝牙时回退内置扬声器
   ▼
蓝牙音箱（A2DP）
```

- 采集与播放都在同一个高优先级线程里处理，读一块写一块，应用层不额外堆积缓冲。
- 采样率按 48 kHz → 44.1 kHz → 16 kHz 依次回退，兼容不同机型。
- 停止时先 `stop()` 打断阻塞中的读写，再在后台线程释放 `AudioRecord` / `AudioTrack`，避免界面卡顿。

## 已知限制

- **蓝牙延迟**：蓝牙音箱走 A2DP 媒体传输，端到端延迟约 **0.2～0.5 秒**，这是协议固有限制。说话时自己可能听到轻微回声——把手机靠近嘴边、音箱朝向听众、不要正对手机，可以明显减轻。
- **后台/锁屏**：当前版本没有做前台服务。切到其他应用或锁屏后，Android 9+ 可能会停止麦克风；使用时请让 App 停留在前台（界面已设置屏幕常亮）。
- **无回声消除（AEC）**：手机麦克风与音箱距离过近会产生回声或啸叫，请拉开距离或调低增益。
- **控件外观**：界面使用系统原生 `Switch` / `SeekBar`，不同厂商 ROM 上控件样式可能略有差异。

## 从源码构建

不想用 Android Studio？本项目采用纯命令行工具链构建（`aapt2 → javac → d8 → zipalign → apksigner`）。

**环境要求**

| 工具 | 版本 |
| --- | --- |
| JDK | 17 |
| Android SDK Platform | 34（`platforms/android-34/android.jar`） |
| Android SDK Build-Tools | 35.0.0 |
| Python | 3.x（把 `classes.dex` 写入 APK） |

```bash
# 1. 修改 build.sh 顶部的 ROOT、SDK 路径为本机路径
# 2. 一键构建
bash build.sh
# 产物：out/LoudMic-v1.0.apk
# 首次构建会自动生成自签名密钥 keystore/loudmic-release.keystore（已加入 .gitignore）
```

重新生成界面预览图（Windows + Microsoft Edge，无头模式截图）：

```bash
bash tools/render_screenshots.sh
```

## 项目结构

```text
LoudMic/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/loudmic/app/
│   │   ├── MainActivity.java      # 权限、音频采集/播放线程、设备路由、界面状态
│   │   └── LevelView.java         # 实时电平条自定义 View
│   └── res/
│       ├── layout/activity_main.xml
│       ├── drawable/              # 背景、卡片、按钮、图标
│       ├── color/                 # 开关配色
│       ├── mipmap-anydpi-v26/     # 自适应图标
│       └── values/                # 应用名、主题、颜色
├── docs/
│   ├── banner.png                 # README 头图
│   ├── screenshots/               # 界面预览图（PNG）
│   └── preview/                   # 界面预览渲染源（HTML，由脚本生成）
├── tools/
│   ├── add_dex.py                 # 把 classes.dex 写入 APK
│   ├── verify.py                  # 校验 APK 结构
│   ├── make_previews.py           # 生成界面预览 HTML
│   └── render_screenshots.sh      # 无头浏览器渲染预览图
├── build.sh                       # 命令行构建脚本
├── LICENSE
└── README.md
```

## 权限说明

| 权限 | 用途 | 授权方式 |
| --- | --- | --- |
| `android.permission.RECORD_AUDIO` | 采集麦克风声音用于实时扩音 | 运行时弹窗申请 |
| `android.permission.MODIFY_AUDIO_SETTINGS` | 设置音频输出路由（蓝牙音箱 / 扬声器） | 安装时自动授予 |

本应用**不申请**网络、存储、通讯录、定位等任何其他权限。

## 许可证

[MIT](LICENSE) © 2026 openclawzhangchong
