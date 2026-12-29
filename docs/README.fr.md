<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · **Français** · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

Un module LSPosed permettant d'utiliser plusieurs assistants vocaux en même temps : Hey Google reste fonctionnel après avoir défini une autre application comme assistant vocal par défaut, y compris écran éteint. Sur HyperOS global, il répare également Super XiaoAi et lui permet d'écouter en parallèle de Hey Google.

Android n'autorise qu'un seul assistant vocal par défaut à la fois. Dès qu'une autre application devient l'assistant par défaut, l'application Google cesse d'écouter Hey Google, et certains téléphones désactivent aussi Hey Google lorsque l'écran est éteint. HyperOS global (y compris xiaomi.eu) ne prend pas en charge Super XiaoAi, ce qui fait échouer l'installation, le réveil vocal, la reconnaissance d'écran et la sélection circulaire.

Chaque fonction dispose de son propre interrupteur. Toutes sont désactivées par défaut ; activez celles dont vous avez besoin dans le module.

## Fonctions

### Général

- **Toujours activer Hey Google** : Permet d'utiliser Hey Google même après avoir choisi un autre assistant vocal par défaut. Un balayage depuis un coin inférieur de l'écran ouvre aussi Google. Redémarrage du téléphone requis.
- **Hey Google écran éteint** : Certains appareils désactivent Hey Google écran éteint faute de support officiel. Activez pour le réveiller écran éteint. Redémarrage de l'app Google requis.

### HyperOS

- **Réparer Super XiaoAi** : Les ROM globales bloquent l'installation de Super XiaoAi (conflit de signature) ou le réveil, la reconnaissance d'écran et le cercle. Activez pour un usage normal. Redémarrage requis.
- **Coexister avec Hey Google** : Sur certains Xiaomi, Hey Google empêche le réveil vocal de Super XiaoAi. Activez pour utiliser les deux ensemble. Accès Root, module KernelSU/Magisk associé et redémarrage requis.
- **Réduire les données envoyées par Super XiaoAi** : Bloque les statistiques d'utilisation, les journaux et les requêtes publicitaires, et n'envoie pas le nombre d'appels par contact. La reconnaissance vocale et les réponses utilisent toujours les serveurs de Xiaomi. Redémarrez Super XiaoAi pour une prise en compte complète.
- **Ne pas envoyer les contacts** : Empêche Super XiaoAi d'envoyer vos contacts aux serveurs de Xiaomi. Les noms peuvent être moins bien reconnus lorsque vous demandez un appel ou un message.
- **Contrôler plus d'appareils Xiaomi Home** : Super XiaoAi ne peut pas contrôler certains appareils Xiaomi Home. Activez pour les contrôler à la voix grâce à des plug-ins. Un plug-in est un fichier JSON sans code ; transmettez le [guide des plug-ins](PLUGIN.md) (en chinois) à une IA pour en créer un pour votre appareil. Appareils Bluetooth uniquement, avec le téléphone à proximité.

### Autres

- La page Accueil affiche l'état du module, le nombre de fonctions actives, l'assistant vocal par défaut ainsi que les versions de l'application Google, de Super XiaoAi et du Réveil vocal Super XiaoAi. Le bouton en haut à droite redémarre l'app Google et Super XiaoAi.
- L'interface est disponible en 11 langues. Elle suit la langue du système par défaut, et vous pouvez en choisir une manuellement sur la page Paramètres.
- Les mises à jour sont recherchées automatiquement à l'ouverture de Super XiaoAi ou de l'application Google, et un message s'affiche si une nouvelle version est disponible. Vous pouvez désactiver cette option ou lancer une recherche manuelle sur la page Paramètres.

## Prérequis

- Android 12 ou ultérieur, appareil avec accès Root, et LSPosed (ou un framework Xposed compatible)
- L'application Google (testé sur la version 17.82)
- Pour les fonctions HyperOS : Super XiaoAi et Réveil vocal Super XiaoAi, installés par vos soins (testé sur Super XiaoAi 7.13.40). « Coexister avec Hey Google » nécessite également KernelSU ou Magisk.
- Testé uniquement sur un Xiaomi 15 Pro (HyperOS 3, xiaomi.eu) jusqu'à présent. D'autres appareils devraient fonctionner en principe ; en cas de problème, signalez-le dans [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues).

## Installation

1. Téléchargez l'APK depuis [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) et installez-le.
2. Activez le module dans LSPosed. Les entrées de portée suivantes sont sélectionnées automatiquement :
   - Framework système (`android`)
   - Application Google (`com.google.android.googlequicksearchbox`), nécessaire pour « Hey Google écran éteint »
   - Lanceur système (`com.miui.home`), nécessaire sous HyperOS pour ouvrir Google en balayant depuis un coin inférieur
   - Super XiaoAi (`com.miui.voiceassist`) et Réveil vocal Super XiaoAi (`com.miui.voicetrigger`), nécessaires pour « Réparer Super XiaoAi »
   - Xiaomi Home (`com.xiaomi.smarthome`), nécessaire pour « Contrôler plus d'appareils Xiaomi Home »
3. Pour « Coexister avec Hey Google », téléchargez également le module associé (`MultiAssistant_module_v1.2.zip`) depuis Releases et installez-le dans KernelSU ou Magisk.
4. Ouvrez Multi Assistant, activez les fonctions souhaitées, puis redémarrez le téléphone ou l'app Google selon la description de chaque interrupteur.

## Limites

- Le module repose sur le code interne du framework système, de l'application Google et de Super XiaoAi ; certaines fonctions peuvent donc cesser de fonctionner après une mise à jour du système ou des applications.
- Après le démarrage, l'application Google ne commence parfois pas à écouter Hey Google d'elle-même. Le module redémarre automatiquement son processus vocal, le réveil peut donc prendre une ou deux minutes après le démarrage.
- « Coexister avec Hey Google » modifie la configuration audio de la plateforme Qualcomm et ne fonctionne que sur les téléphones équipés de puces Qualcomm. La partition système elle-même n'est pas modifiée ; la désinstallation du module associé rétablit la configuration d'origine.
- Aucune donnée n'est collectée. Le module ne contacte GitHub que pour rechercher des mises à jour ; si « Rechercher automatiquement les mises à jour » est désactivé, uniquement lors d'une recherche manuelle.

## Compilation

Nécessite le JDK 17+ et le SDK Android. Exécutez `gradle assembleRelease`. Sans configuration de signature, la clé debug est utilisée. Le module associé est empaqueté avec `build_module.sh`.

## Licence

Ce projet est publié sous licence [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) et n'est affilié ni à Google ni à Xiaomi.
