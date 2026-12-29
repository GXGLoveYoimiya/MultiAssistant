<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · **English** · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

An LSPosed module that lets you use multiple voice assistants at the same time: Hey Google keeps working after you set another app as the default voice assistant, including with the screen off. On global HyperOS, it also fixes Super XiaoAi and lets it listen alongside Hey Google.

Android allows only one default voice assistant at a time. Once another app becomes the default, the Google app stops listening for Hey Google, and some phones also disable Hey Google when the screen is off. Global HyperOS (including xiaomi.eu) does not support Super XiaoAi, so installation, voice wake-up, screen recognition, and circle select all fail.

Each feature has its own switch. All are off by default; turn on what you need in the module.

## Features

### General

- **Always enable Hey Google**: Keep Hey Google working even when another app is set as the default voice assistant. Swiping in from a bottom corner of the screen also opens Google. Takes effect after reboot.
- **Hey Google with screen off**: Some phones do not support official Google voice wake-up and disable Hey Google when the screen is off. Enable to wake with screen off. Takes effect after restarting the Google app.

### HyperOS

- **Fix Super XiaoAi**: Global ROMs do not support Super XiaoAi, causing install signature conflicts or broken wake-up, screen recognition, and circle select. Enable for normal installation and use. Takes effect after reboot.
- **Coexist with Hey Google**: On some Xiaomi phones, enabling Hey Google breaks Super XiaoAi voice wake-up. Enable to use both together. Requires Root access and the companion KernelSU/Magisk module. Takes effect after reboot.
- **Reduce Super XiaoAi data reporting**: Blocks usage statistics, logs, ad requests, and uploads of how often you call each contact. Speech recognition and answers still use Xiaomi servers. Restart Super XiaoAi to apply fully.
- **Do not upload contacts**: Stops Super XiaoAi from uploading your contacts to Xiaomi servers. It may be less accurate at recognizing names when you ask it to call or message someone.
- **Control more Xiaomi Home devices**: Super XiaoAi cannot control some Xiaomi Home devices. Enable to control them by voice with device plugins. A plugin is a JSON file without any code; give the [plugin guide](PLUGIN.md) (in Chinese) to an AI to make one for your own device. Bluetooth devices only, and the phone must be nearby.

### Other

- The home page shows the module status, the number of features turned on, the default voice assistant, and the versions of the Google app, Super XiaoAi, and Super XiaoAi voice wake-up. The button in the top-right corner restarts the Google app and Super XiaoAi.
- The interface is available in 11 languages. It follows the system language by default, and you can choose one manually on the Settings page.
- Updates are checked automatically when you open Super XiaoAi or the Google app, and a dialog appears when a new version is available. You can turn this off or check manually on the Settings page.

## Requirements

- Android 12 or later, rooted, with LSPosed (or a compatible Xposed framework)
- The Google app (tested on 17.82)
- For the HyperOS features: Super XiaoAi and Super XiaoAi voice wake-up, installed by yourself (tested on Super XiaoAi 7.13.40). "Coexist with Hey Google" also needs KernelSU or Magisk.
- So far only tested on a Xiaomi 15 Pro (HyperOS 3, xiaomi.eu). Other devices should work in principle; if you run into problems, please report them in [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues).

## Installation

1. Download the APK from [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) and install it.
2. Enable the module in LSPosed. The following scope entries are selected automatically:
   - System Framework (`android`)
   - Google app (`com.google.android.googlequicksearchbox`), needed by "Hey Google with screen off"
   - System launcher (`com.miui.home`), needed on HyperOS to open Google by swiping from a bottom corner
   - Super XiaoAi (`com.miui.voiceassist`) and Super XiaoAi voice wake-up (`com.miui.voicetrigger`), needed by "Fix Super XiaoAi"
   - Xiaomi Home (`com.xiaomi.smarthome`), needed by "Control more Xiaomi Home devices"
3. For "Coexist with Hey Google", also download the companion module (`MultiAssistant_module_v1.2.zip`) from Releases and install it in KernelSU or Magisk.
4. Open Multi Assistant, turn on the features you need, then reboot the phone or restart the Google app as each switch describes.

## Limitations

- The module relies on internal code of the system framework, the Google app, and Super XiaoAi, so some features may stop working after system or app updates.
- After boot, the Google app sometimes does not start listening for Hey Google on its own. The module restarts its voice process automatically, so wake-up may take a minute or two to become available after boot.
- "Coexist with Hey Google" changes the audio configuration of the Qualcomm platform and only works on phones with Qualcomm chips. The system partition itself is not modified; uninstalling the companion module restores the original configuration.
- No data is collected. The module only contacts GitHub to check for updates; with "Check for updates automatically" turned off, only when you check manually.

## Building

Requires JDK 17+ and the Android SDK. Run `gradle assembleRelease`. Without a signing config, the debug key is used. The companion module is packaged with `build_module.sh`.

## License

This project is released under [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) and is not affiliated with Google or Xiaomi.
