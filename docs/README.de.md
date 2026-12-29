<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · **Deutsch** · [Русский](README.ru.md) · [Português](README.pt.md)

Ein LSPosed-Modul, mit dem sich mehrere Sprachassistenten gleichzeitig nutzen lassen: Hey Google funktioniert weiterhin, nachdem eine andere App als Standard-Sprachassistent festgelegt wurde, auch bei ausgeschaltetem Bildschirm. Auf dem globalen HyperOS repariert es zudem Super XiaoAi und ermöglicht das gleichzeitige Mithören mit Hey Google.

Android erlaubt immer nur einen Standard-Sprachassistenten zur gleichen Zeit. Sobald eine andere App als Standard festgelegt wird, hört die Google-App auf, auf Hey Google zu lauschen, und einige Smartphones deaktivieren Hey Google auch bei ausgeschaltetem Bildschirm. Das globale HyperOS (einschließlich xiaomi.eu) unterstützt Super XiaoAi nicht, sodass Installation, Sprachaktivierung, Bildschirmerkennung und Einkreisen fehlschlagen.

Jede Funktion hat einen eigenen Schalter. Alle sind standardmäßig deaktiviert; schalte im Modul ein, was benötigt wird.

## Funktionen

### Allgemein

- **Hey Google immer aktivieren**: Hey Google bleibt nutzbar, auch wenn eine andere App als Standard-Sprachassistent gewählt ist. Wischen aus einer unteren Bildschirmecke öffnet ebenfalls Google. Neustart erforderlich.
- **Hey Google bei Display aus**: Manche Geräte deaktivieren Hey Google ohne offiziellen Support bei ausgeschaltetem Display. Aktivieren für Nutzung im Standby. Neustart der Google-App erforderlich.

### HyperOS

- **Super XiaoAi reparieren**: Globale ROMs blockieren Super XiaoAi (Signaturkonflikt) oder Aktivierung, Bildschirmerkennung und Einkreisen. Aktivieren für normale Nutzung. Neustart erforderlich.
- **Koexistenz mit Hey Google**: Auf manchen Xiaomi-Geräten blockiert Hey Google die Sprachaktivierung von Super XiaoAi. Aktivieren für parallele Nutzung. Root, das zugehörige KernelSU/Magisk-Modul und Neustart erforderlich.
- **Datenübertragung von Super XiaoAi reduzieren**: Blockiert Nutzungsstatistiken, Protokolle und Werbeanfragen und überträgt nicht, wie oft Sie mit einzelnen Kontakten telefonieren. Spracherkennung und Antworten nutzen weiterhin Xiaomi-Server. Wird nach einem Neustart von Super XiaoAi vollständig wirksam.
- **Kontakte nicht hochladen**: Verhindert, dass Super XiaoAi Ihre Kontakte auf Xiaomi-Server hochlädt. Namen werden bei Anrufen oder Nachrichten möglicherweise weniger genau erkannt.
- **Weitere Xiaomi Home-Geräte steuern**: Super XiaoAi kann einige Xiaomi Home-Geräte nicht steuern. Aktivieren, um sie mit Geräte-Plug-ins per Sprache zu steuern. Ein Plug-in ist eine JSON-Datei ohne Code; mit der [Plug-in-Anleitung](PLUGIN.md) (auf Chinesisch) kann eine KI eines für das eigene Gerät erstellen. Nur für Bluetooth-Geräte, das Telefon muss in der Nähe sein.

### Sonstiges

- Die Seite Start zeigt den Modulstatus, die Anzahl der aktiven Funktionen, den Standard-Sprachassistenten sowie die Versionen der Google-App, von Super XiaoAi und von Super XiaoAi Sprachaktivierung. Die Schaltfläche oben rechts startet die Google-App und Super XiaoAi neu.
- Die Oberfläche ist in 11 Sprachen verfügbar. Standardmäßig folgt sie der Systemsprache; auf der Seite Einstellungen lässt sich eine Sprache manuell auswählen.
- Beim Öffnen von Super XiaoAi oder der Google App wird automatisch nach Updates gesucht; ist eine neue Version verfügbar, erscheint ein Hinweis. Auf der Seite Einstellungen lässt sich das ausschalten oder manuell suchen.

## Voraussetzungen

- Android 12 oder neuer, Root-Zugriff und LSPosed (oder ein kompatibles Xposed-Framework)
- Die Google-App (getestet mit 17.82)
- Für die HyperOS-Funktionen: Super XiaoAi und Super XiaoAi Sprachaktivierung, selbst installiert (getestet mit Super XiaoAi 7.13.40). „Koexistenz mit Hey Google“ erfordert außerdem KernelSU oder Magisk.
- Bisher nur auf einem Xiaomi 15 Pro (HyperOS 3, xiaomi.eu) getestet. Andere Geräte sollten grundsätzlich funktionieren; bei Problemen bitte in [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues) melden.

## Installation

1. Die APK aus [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) herunterladen und installieren.
2. Das Modul in LSPosed aktivieren. Folgende Geltungsbereiche werden automatisch ausgewählt:
   - System-Framework (`android`)
   - Google-App (`com.google.android.googlequicksearchbox`), erforderlich für „Hey Google bei Display aus“
   - System-Launcher (`com.miui.home`), unter HyperOS nötig, um Google per Wischen aus einer unteren Ecke zu öffnen
   - Super XiaoAi (`com.miui.voiceassist`) und Super XiaoAi Sprachaktivierung (`com.miui.voicetrigger`), erforderlich für „Super XiaoAi reparieren“
   - Xiaomi Home (`com.xiaomi.smarthome`), erforderlich für „Weitere Xiaomi Home-Geräte steuern“
3. Für „Koexistenz mit Hey Google“ zusätzlich das zugehörige Modul (`MultiAssistant_module_v1.2.zip`) aus Releases herunterladen und in KernelSU oder Magisk installieren.
4. Multi Assistant öffnen, die benötigten Funktionen einschalten und anschließend das Smartphone oder die Google-App wie beim jeweiligen Schalter beschrieben neu starten.

## Einschränkungen

- Das Modul stützt sich auf internen Code des System-Frameworks, der Google-App und von Super XiaoAi, weshalb einige Funktionen nach System- oder App-Updates nicht mehr funktionieren können.
- Nach dem Hochfahren beginnt die Google-App manchmal nicht selbstständig, auf Hey Google zu lauschen. Das Modul startet ihren Sprachprozess automatisch neu, sodass die Aktivierung nach dem Booten ein bis zwei Minuten dauern kann.
- „Koexistenz mit Hey Google“ ändert die Audiokonfiguration der Qualcomm-Plattform und funktioniert nur auf Geräten mit Qualcomm-Chips. Die Systempartition selbst wird nicht verändert; durch Deinstallieren des zugehörigen Moduls wird die ursprüngliche Konfiguration wiederhergestellt.
- Es werden keine Daten erhoben. Das Modul kontaktiert GitHub nur, um nach Updates zu suchen; ist „Automatisch nach Updates suchen“ ausgeschaltet, nur bei manueller Suche.

## Kompilieren

Erfordert JDK 17+ und das Android SDK. `gradle assembleRelease` ausführen. Ohne Signaturkonfiguration wird mit dem Debug-Schlüssel signiert. Das zugehörige Modul wird mit `build_module.sh` gepackt.

## Lizenz

Dieses Projekt wird unter [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) veröffentlicht und steht in keiner Verbindung zu Google oder Xiaomi.
