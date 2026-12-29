<img src="icon.png" width="96" alt="">

# Multi Assistant

**简体中文** · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

一个 LSPosed 模块，让多个语音助手同时可用：把默认语音助手换成其他应用后，Hey Google 仍然可以使用，熄屏时也能唤醒；在 HyperOS 国际版上修复超级小爱，并让它和 Hey Google 同时监听。

Android 同一时间只允许一个默认语音助手。把默认语音助手换成其他应用后，Google 应用会停止监听 Hey Google；部分手机熄屏后也会停用 Hey Google。HyperOS 国际版（包括 xiaomi.eu）默认不支持超级小爱，安装、语音唤醒、识屏和画圈都会出问题。

每个功能都有单独的开关，默认全部关闭，在模块里按需打开。

## 功能

### 通用

- **始终启用 Hey Google**：开启后，将默认语音助手改为其他应用时仍可使用 Hey Google，也可以从屏幕底部角落滑动打开 Google。重启手机后生效。
- **熄屏可用 Hey Google**：部分手机不受 Google 官方语音唤醒支持，熄屏后会自动停用 Hey Google。开启后熄屏也能正常唤醒。重启 Google 应用后生效。

### HyperOS

- **修复超级小爱**：国际版系统默认不支持超级小爱，会因签名冲突无法安装，或唤醒、识屏、画圈异常。开启后可正常安装和使用。重启手机后生效。
- **与 Hey Google 共存**：部分小米手机开启 Hey Google 后会导致超级小爱无法语音唤醒。开启后可让两者同时可用。需要 Root 权限和配套的 KernelSU/Magisk 模块，重启手机后生效。
- **减少小爱上报数据**：拦截使用统计、日志和广告请求，不上传与各联系人的通话次数。语音识别和回答仍会使用小米的服务器。重启超级小爱后完全生效。
- **不上传联系人**：不让超级小爱把联系人上传到小米的服务器。让小爱打电话或发消息时，识别姓名可能不如之前准确。
- **控制更多米家设备**：超级小爱无法控制部分米家设备。开启后，可通过设备插件用语音控制它们。插件是不含代码的 JSON 文件，可以按照[插件开发说明](PLUGIN.md)让 AI 为自己的设备制作。仅支持蓝牙设备，手机需在设备附近。

### 其他

- 主页显示模块状态、已开启的功能数、默认语音助手，以及 Google 应用、超级小爱和超级小爱语音唤醒的版本；右上角的按钮可以重启 Google 应用和超级小爱。
- 界面支持 11 种语言，默认跟随系统，也可以在“设置”页手动选择。
- 打开超级小爱或 Google 应用时自动检查更新，有新版本时弹窗提示。可以在设置页关闭，也可以手动检查。

## 要求

- Android 12 及以上，已 Root，装有 LSPosed（或兼容的 Xposed 框架）
- Google 应用（在 17.82 上测试）
- HyperOS 功能：超级小爱和超级小爱语音唤醒需要自行安装（在超级小爱 7.13.40 上测试）；“与 Hey Google 共存”还需要 KernelSU 或 Magisk
- 目前只在 Xiaomi 15 Pro（HyperOS 3，xiaomi.eu）上实测过。其他机型理论上也能用，遇到问题欢迎在 [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues) 反馈。

## 安装

1. 从 [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) 下载 APK 并安装。
2. 在 LSPosed 中启用模块。作用域会自动勾选以下几项：
   - 系统框架（`android`）
   - Google 应用（`com.google.android.googlequicksearchbox`），“熄屏可用 Hey Google”需要它
   - 系统桌面（`com.miui.home`），HyperOS 上从底部角落滑动打开 Google 需要它
   - 超级小爱（`com.miui.voiceassist`）和超级小爱语音唤醒（`com.miui.voicetrigger`），“修复超级小爱”需要它们
   - 米家（`com.xiaomi.smarthome`），“控制更多米家设备”需要它
3. 需要“与 Hey Google 共存”时，再从 Releases 下载配套模块（`MultiAssistant_module_v1.2.zip`），在 KernelSU 或 Magisk 中安装。
4. 打开 Multi Assistant，打开需要的功能，然后按开关说明重启手机或 Google 应用。

## 局限

- 模块依赖系统框架、Google 应用和超级小爱的内部代码，系统或应用更新后部分功能可能失效。
- 开机后 Google 应用有时不会自动开始监听 Hey Google，模块会自动重启它的语音进程，所以开机后可能要等一两分钟才能唤醒。
- “与 Hey Google 共存”修改的是高通平台的音频配置，只对高通芯片的手机有效。系统分区本身不会被修改，卸载配套模块即可还原。
- 不收集任何数据。只有检查更新时才会访问 GitHub 查询新版本；关闭“自动检查更新”后，只在手动检查时访问。

## 编译

需要 JDK 17+ 和 Android SDK，运行 `gradle assembleRelease` 即可。找不到签名配置时用 debug 密钥签名。配套模块用 `build_module.sh` 打包。

## 许可

本项目以 [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) 发布，与 Google 和小米公司无关。
