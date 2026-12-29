<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · **繁體中文（香港）** · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

一個 LSPosed 模組，讓多個語音助手同時可用：把預設語音助手換成其他應用程式後，Hey Google 仍然可以使用，熄屏時亦能喚醒；在國際版 HyperOS 上修復超級小愛，並讓它和 Hey Google 同時監聽。

Android 同一時間只允許一個預設語音助手。把預設語音助手換成其他應用程式後，Google 應用程式會停止監聽 Hey Google；部分手機熄屏後亦會停用 Hey Google。國際版 HyperOS（包括 xiaomi.eu）預設不支援超級小愛，安裝、語音喚醒、識屏和畫圈都會出現問題。

每個功能都有獨立的開關，預設全部關閉，在模組內按需要開啟。

## 功能

### 一般

- **始終啟用 Hey Google**：開啟後，將預設語音助手改為其他應用程式時仍可使用 Hey Google，也可以從螢幕底部角落滑動開啟 Google。重啟手機後生效。
- **熄屏可用 Hey Google**：部分手機不受 Google 官方語音喚醒支援，熄屏後會自動停用 Hey Google。開啟後熄屏亦能正常喚醒。重啟 Google 應用程式後生效。

### HyperOS

- **修復超級小愛**：國際版系統預設不支援超級小愛，會因簽名衝突無法安裝，或喚醒、識屏、畫圈異常。開啟後可正常安裝和使用。重啟手機後生效。
- **與 Hey Google 共存**：部分小米手機開啟 Hey Google 後會導致超級小愛無法語音喚醒。開啟後可讓兩者同時可用。需要 Root 權限和配套的 KernelSU/Magisk 模組，重啟手機後生效。
- **減少小愛回報資料**：攔截使用統計、記錄檔和廣告請求，不上載與各聯絡人的通話次數。語音識別和回答仍會使用小米的伺服器。重新啟動超級小愛後完全生效。
- **不上載聯絡人**：不讓超級小愛將聯絡人上載至小米的伺服器。請小愛致電或傳送訊息時，識別姓名可能不如之前準確。
- **控制更多米家裝置**：超級小愛無法控制部分米家裝置。開啟後，可透過裝置外掛程式以語音控制這些裝置。外掛程式是不含程式碼的 JSON 檔案，可以按照[外掛程式開發說明](PLUGIN.md)（簡體中文）讓 AI 為自己的裝置製作。僅支援藍牙裝置，手機需在裝置附近。

### 其他

- 主頁顯示模組狀態、已開啟的功能數、預設語音助手，以及 Google 應用程式、超級小愛和超級小愛語音喚醒的版本；右上角的按鈕可以重啟 Google 應用程式和超級小愛。
- 介面支援 11 種語言，預設跟隨系統，亦可在「設定」頁面手動選擇。
- 開啟超級小愛或 Google 應用程式時自動檢查更新，有新版本時顯示對話框。可以在設定頁面關閉，也可以手動檢查。

## 要求

- Android 12 及以上，已 Root，裝有 LSPosed（或兼容的 Xposed 框架）
- Google 應用程式（於 17.82 測試）
- HyperOS 功能：超級小愛和超級小愛語音喚醒需要自行安裝（於超級小愛 7.13.40 測試）；「與 Hey Google 共存」還需要 KernelSU 或 Magisk
- 目前只在 Xiaomi 15 Pro（HyperOS 3，xiaomi.eu）上實測過。其他機型理論上亦能使用，遇到問題歡迎在 [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues) 回報。

## 安裝

1. 從 [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) 下載 APK 並安裝。
2. 在 LSPosed 中啟用模組。作用域會自動剔選以下幾項：
   - 系統框架（`android`）
   - Google 應用程式（`com.google.android.googlequicksearchbox`），「熄屏可用 Hey Google」需要它
   - 系統桌面（`com.miui.home`），在 HyperOS 上從底部角落滑動開啟 Google 需要它
   - 超級小愛（`com.miui.voiceassist`）和超級小愛語音喚醒（`com.miui.voicetrigger`），「修復超級小愛」需要它們
   - 米家（`com.xiaomi.smarthome`），「控制更多米家裝置」需要它
3. 需要「與 Hey Google 共存」時，再從 Releases 下載配套模組（`MultiAssistant_module_v1.2.zip`），在 KernelSU 或 Magisk 中安裝。
4. 開啟 Multi Assistant，打開需要的功能，然後按開關說明重啟手機或 Google 應用程式。

## 局限

- 模組依賴系統框架、Google 應用程式和超級小愛的內部程式碼，系統或應用程式更新後部分功能可能會失效。
- 開機後 Google 應用程式有時不會自動開始監聽 Hey Google，模組會自動重啟其語音進程，所以開機後可能要等一兩分鐘才能喚醒。
- 「與 Hey Google 共存」修改的是 Qualcomm 平台的音訊配置，只對配備 Qualcomm 晶片的手機有效。系統分區本身不會被修改，解除安裝配套模組即可還原。
- 不收集任何資料。只有檢查更新時才會連接 GitHub 查詢新版本；關閉「自動檢查更新」後，只在手動檢查時連接。

## 編譯

需要 JDK 17+ 和 Android SDK，執行 `gradle assembleRelease` 即可。找不到簽名配置時會使用 debug 密鑰簽名。配套模組用 `build_module.sh` 打包。

## 許可

本項目以 [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) 發布，與 Google 和小米公司無關。
