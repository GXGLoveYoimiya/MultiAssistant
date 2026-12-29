<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · **日本語** · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

複数の音声アシスタントを同時に使えるようにする LSPosed モジュールです。デフォルトの音声アシスタントを別のアプリに変更しても Hey Google を使え、画面オフでも起動できます。グローバル版 HyperOS では Super XiaoAi を修復し、Hey Google と同時に待ち受けられるようにします。

Android では、デフォルトの音声アシスタントは一度に 1 つしか設定できません。別のアプリをデフォルトにすると Google アプリは Hey Google の待ち受けを停止し、端末によっては画面オフ時にも Hey Google が停止します。グローバル版 HyperOS（xiaomi.eu を含む）は Super XiaoAi に対応しておらず、インストール、音声起動、画面認識、囲んで検索がいずれも正常に動作しません。

機能ごとに個別のスイッチがあり、初期状態ではすべてオフです。必要な機能をモジュール内でオンにしてください。

## 機能

### 一般

- **Hey Google を常時有効**：デフォルト音声アシスタントを変更しても Hey Google を使えます。画面下の隅からスワイプしても Google を開けます。再起動後に有効になります。
- **画面オフで Hey Google**：公式の音声起動に非対応な端末では画面オフ時に Hey Google が停止します。有効にすると画面オフでも起動できます。Google アプリの再起動後に有効になります。

### HyperOS

- **Super XiaoAi を修復**：グローバル版では署名の競合でインストールできない、または起動・画面認識・囲んで検索が正常に動作しません。有効にすると正常に利用できます。再起動後に有効になります。
- **Hey Google と共存**：一部の Xiaomi 端末では Hey Google が有効だと Super XiaoAi の音声起動が使えません。有効にすると両方同時に使えます。Root 権限と付属の KernelSU/Magisk モジュールが必要で、再起動後に有効になります。
- **Super XiaoAi のデータ送信を減らす**：使用統計、ログ、広告のリクエストをブロックし、連絡先ごとの通話回数を送信しません。音声認識と回答には引き続き Xiaomi のサーバーを使用します。Super XiaoAi の再起動後に完全に有効になります。
- **連絡先をアップロードしない**：Super XiaoAi が連絡先を Xiaomi のサーバーにアップロードしないようにします。電話やメッセージを頼むときに、名前の認識精度が下がる場合があります。
- **操作できる Xiaomi Home デバイスを追加**：Super XiaoAi では一部の Xiaomi Home デバイスを操作できません。有効にすると、デバイスプラグインを使って音声で操作できます。プラグインはコードを含まない JSON ファイルで、[プラグイン開発ガイド](PLUGIN.md)（中国語）を AI に渡せば自分のデバイス用に作成できます。対応するのは Bluetooth デバイスのみで、スマートフォンが近くにある必要があります。

### その他

- ホームにはモジュールの状態、有効な機能の数、デフォルトの音声アシスタント、Google アプリ・Super XiaoAi・Super XiaoAi 音声起動のバージョンが表示されます。右上のボタンで Google アプリと Super XiaoAi を再起動できます。
- 画面は 11 言語に対応しています。初期設定ではシステムの言語に従い、「設定」ページで手動で選ぶこともできます。
- Super XiaoAi または Google アプリを開いたときにアップデートを自動で確認し、新しいバージョンがあればダイアログで通知します。設定ページでオフにでき、手動での確認もできます。

## 必要なもの

- Android 12 以降、root 化済み、LSPosed（または互換の Xposed フレームワーク）
- Google アプリ（17.82 で動作確認）
- HyperOS の機能を使う場合：Super XiaoAi と Super XiaoAi 音声起動を各自でインストール（Super XiaoAi 7.13.40 で動作確認）。「Hey Google と共存」には KernelSU または Magisk も必要です。
- 現在は Xiaomi 15 Pro（HyperOS 3、xiaomi.eu）でのみ動作確認しています。ほかの機種でも動作する見込みです。問題があれば [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues) でお知らせください。

## インストール

1. [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) から APK をダウンロードしてインストールします。
2. LSPosed でモジュールを有効にします。次のスコープが自動で選択されます。
   - システムフレームワーク（`android`）
   - Google アプリ（`com.google.android.googlequicksearchbox`）：「画面オフで Hey Google」に必要
   - システムランチャー（`com.miui.home`）：HyperOS で画面下の隅からスワイプして Google を開くのに必要
   - Super XiaoAi（`com.miui.voiceassist`）と Super XiaoAi 音声起動（`com.miui.voicetrigger`）：「Super XiaoAi を修復」に必要
   - Xiaomi Home（`com.xiaomi.smarthome`）：「操作できる Xiaomi Home デバイスを追加」に必要
3. 「Hey Google と共存」を使う場合は、Releases から付属モジュール（`MultiAssistant_module_v1.2.zip`）もダウンロードし、KernelSU または Magisk でインストールします。
4. Multi Assistant を開いて必要な機能をオンにし、各スイッチの説明に従って端末または Google アプリを再起動します。

## 制限事項

- システムフレームワーク、Google アプリ、Super XiaoAi の内部コードに依存しているため、システムやアプリの更新後に一部の機能が動作しなくなる可能性があります。
- 起動直後に Google アプリが Hey Google の待ち受けを自動で始めないことがあります。モジュールが音声プロセスを自動で再起動するため、起動後 1〜2 分ほどで使えるようになります。
- 「Hey Google と共存」は Qualcomm プラットフォームのオーディオ設定を変更するもので、Qualcomm チップ搭載の端末でのみ有効です。システムパーティション自体は変更せず、付属モジュールをアンインストールすれば元に戻ります。
- データは一切収集しません。GitHub にアクセスするのはアップデートを確認するときだけです。「アップデートを自動で確認」をオフにすると、手動で確認したときだけアクセスします。

## ビルド

JDK 17 以降と Android SDK が必要です。`gradle assembleRelease` を実行してください。署名設定がない場合は debug 鍵で署名されます。付属モジュールは `build_module.sh` でパッケージ化します。

## ライセンス

本プロジェクトは [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) で公開しています。Google および Xiaomi とは関係ありません。
