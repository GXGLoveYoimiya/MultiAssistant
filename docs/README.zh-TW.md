<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · **繁體中文（台灣）** · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

一個 LSPosed 模組，讓多個語音助理同時可用：把預設語音助理換成其他應用程式後，Hey Google 仍然可以使用，螢幕關閉時也能喚醒；在國際版 HyperOS 上修復超級小愛，並讓它和 Hey Google 同時監聽。

Android 同一時間只允許一個預設語音助理。把預設語音助理換成其他應用程式後，Google 應用程式會停止監聽 Hey Google；部分手機螢幕關閉後也會停用 Hey Google。國際版 HyperOS（包含 xiaomi.eu）預設不支援超級小愛，安裝、語音喚醒、識屏與畫圈都會出現問題。

每個功能都有獨立的開關，預設全部關閉，在模組中依需求開啟。

## 功能

### 一般

- **始終啟用 Hey Google**：開啟後，將預設語音助理改為其他應用程式時仍可使用 Hey Google，也可以從螢幕底部角落滑動開啟 Google。重新啟動手機後生效。
- **螢幕關閉時可用 Hey Google**：部分手機不受 Google 官方語音喚醒支援，螢幕關閉後會自動停用 Hey Google。開啟後螢幕關閉也能正常喚醒。重新啟動 Google 應用程式後生效。

### HyperOS

- **修復超級小愛**：國際版系統預設不支援超級小愛，會因簽章衝突無法安裝，或喚醒、識屏、畫圈異常。開啟後可正常安裝與使用。重新啟動手機後生效。
- **與 Hey Google 共存**：部分小米手機開啟 Hey Google 後會導致超級小愛無法語音喚醒。開啟後可讓兩者同時可用。需要 Root 權限與配套的 KernelSU/Magisk 模組，重新啟動手機後生效。
- **減少小愛回報資料**：攔截使用統計、記錄檔和廣告請求，不上傳與各聯絡人的通話次數。語音辨識和回答仍會使用小米的伺服器。重新啟動超級小愛後完全生效。
- **不上傳聯絡人**：不讓超級小愛將聯絡人上傳至小米的伺服器。請小愛撥打電話或傳送訊息時，辨識姓名可能不如之前準確。
- **控制更多米家裝置**：超級小愛無法控制部分米家裝置。開啟後，可透過裝置外掛以語音控制這些裝置。外掛是不含程式碼的 JSON 檔案，可以依照[外掛開發說明](PLUGIN.md)（簡體中文）讓 AI 為自己的裝置製作。僅支援藍牙裝置，手機需在裝置附近。

### 其他

- 首頁顯示模組狀態、已開啟的功能數、預設語音助理，以及 Google 應用程式、超級小愛與超級小愛語音喚醒的版本；右上角的按鈕可以重新啟動 Google 應用程式與超級小愛。
- 介面支援 11 種語言，預設跟隨系統，也可以在「設定」頁面手動選擇。
- 開啟超級小愛或 Google 應用程式時自動檢查更新，有新版本時顯示對話方塊。可以在設定頁面關閉，也可以手動檢查。

## 需求

- Android 12 及以上版本，已取得 Root 權限，並安裝 LSPosed（或相容的 Xposed 框架）
- Google 應用程式（於 17.82 版本測試）
- HyperOS 功能：超級小愛與超級小愛語音喚醒需要自行安裝（於超級小愛 7.13.40 版本測試）；「與 Hey Google 共存」還需要 KernelSU 或 Magisk
- 目前僅在 Xiaomi 15 Pro（HyperOS 3，xiaomi.eu）上實測過。其他機型理論上也能使用，遇到問題歡迎至 [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues) 回報。

## 安裝

1. 從 [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) 下載 APK 並安裝。
2. 在 LSPosed 中啟用模組。作用範圍會自動勾選以下項目：
   - 系統框架（`android`）
   - Google 應用程式（`com.google.android.googlequicksearchbox`），「螢幕關閉時可用 Hey Google」需要它
   - 系統桌面（`com.miui.home`），在 HyperOS 上從底部角落滑動開啟 Google 需要它
   - 超級小愛（`com.miui.voiceassist`）與超級小愛語音喚醒（`com.miui.voicetrigger`），「修復超級小愛」需要它們
   - 米家（`com.xiaomi.smarthome`），「控制更多米家裝置」需要它
3. 需要「與 Hey Google 共存」時，再從 Releases 下載配套模組（`MultiAssistant_module_v1.2.zip`），在 KernelSU 或 Magisk 中安裝。
4. 開啟 Multi Assistant，打開需要的功能，再依各開關說明重新啟動手機或 Google 應用程式。

## 限制

- 模組依賴系統框架、Google 應用程式與超級小愛的內部程式碼，系統或應用程式更新後部分功能可能會失效。
- 開機後 Google 應用程式有時不會自動開始監聽 Hey Google，模組會自動重新啟動其語音程序，因此開機後可能需要等待一兩分鐘才能喚醒。
- 「與 Hey Google 共存」修改的是 Qualcomm 平台的音訊設定，僅對搭載 Qualcomm 晶片的手機有效。系統分割區本身不會被修改，解除安裝配套模組即可還原。
- 不收集任何資料。僅在檢查更新時才會連線至 GitHub 查詢新版本；關閉「自動檢查更新」後，只在手動檢查時連線。

## 建置

需要 JDK 17+ 與 Android SDK，執行 `gradle assembleRelease` 即可。找不到簽章設定時會使用 debug 金鑰簽章。配套模組使用 `build_module.sh` 打包。

## 授權

本專案以 [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) 授權釋出，與 Google 及小米公司無關。
