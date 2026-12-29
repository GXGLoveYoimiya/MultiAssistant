<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · **Español** · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

Un módulo de LSPosed que permite usar varios asistentes de voz al mismo tiempo: Hey Google sigue funcionando aunque establezcas otra aplicación como asistente de voz predeterminado, incluso con la pantalla apagada. En HyperOS global, también repara Super XiaoAi y permite que escuche junto con Hey Google.

Android solo permite un asistente de voz predeterminado a la vez. Cuando otra aplicación pasa a ser el predeterminado, la app de Google deja de escuchar Hey Google, y algunos teléfonos también desactivan Hey Google cuando la pantalla está apagada. HyperOS global (incluido xiaomi.eu) no es compatible con Super XiaoAi, por lo que fallan la instalación, la activación por voz, el reconocimiento de pantalla y la búsqueda circular.

Cada función tiene su propio interruptor. Todas están desactivadas de forma predeterminada; activa en el módulo las que necesites.

## Funciones

### General

- **Activar siempre Hey Google**: Mantiene activo Hey Google aunque cambies el asistente de voz predeterminado. Deslizar desde una esquina inferior de la pantalla también abre Google. Requiere reiniciar el teléfono.
- **Hey Google con pantalla apagada**: Algunos dispositivos no admiten la activación oficial de Google y apagan Hey Google sin pantalla. Actívalo para usarlo con pantalla apagada. Requiere reiniciar la app de Google.

### HyperOS

- **Reparar Super XiaoAi**: Las ROM globales impiden instalar Super XiaoAi por conflictos de firma o rompen la activación, reconocimiento y búsqueda circular. Actívalo para usarlo con normalidad. Requiere reiniciar el teléfono.
- **Coexistir con Hey Google**: En algunos Xiaomi, activar Hey Google desactiva la voz de Super XiaoAi. Actívalo para usar ambos a la vez. Requiere Root, el módulo complementario de KernelSU/Magisk y reiniciar el teléfono.
- **Reducir los datos que envía Super XiaoAi**: Bloquea las estadísticas de uso, los registros y las solicitudes de anuncios, y no sube cuántas veces llamas a cada contacto. El reconocimiento de voz y las respuestas siguen usando los servidores de Xiaomi. Reinicia Super XiaoAi para aplicarlo por completo.
- **No subir los contactos**: Evita que Super XiaoAi suba tus contactos a los servidores de Xiaomi. Puede reconocer peor los nombres cuando le pidas llamar o enviar un mensaje.
- **Controlar más dispositivos de Xiaomi Home**: Super XiaoAi no puede controlar algunos dispositivos de Xiaomi Home. Actívalo para controlarlos por voz mediante complementos. Un complemento es un archivo JSON sin código; entrega la [guía de complementos](PLUGIN.md) (en chino) a una IA para crear uno para tu dispositivo. Solo admite dispositivos Bluetooth y el teléfono debe estar cerca.

### Otros

- La página Inicio muestra el estado del módulo, el número de funciones activas, el asistente de voz predeterminado y las versiones de la app de Google, Super XiaoAi y Activación por voz de Super XiaoAi. El botón de la esquina superior derecha reinicia la app de Google y Super XiaoAi.
- La interfaz está disponible en 11 idiomas. Sigue el idioma del sistema de forma predeterminada y se puede elegir uno manualmente en la página Ajustes.
- Las actualizaciones se buscan automáticamente al abrir Super XiaoAi o la aplicación de Google, y se muestra un aviso si hay una versión nueva. Puedes desactivarlo o buscarlas manualmente en la página Ajustes.

## Requisitos

- Android 12 o superior, acceso Root y LSPosed (o un marco Xposed compatible)
- La app de Google (probado en la versión 17.82)
- Para las funciones de HyperOS: Super XiaoAi y Activación por voz de Super XiaoAi, instalados por ti mismo (probado en Super XiaoAi 7.13.40). “Coexistir con Hey Google” también requiere KernelSU o Magisk.
- Hasta ahora solo se ha probado en un Xiaomi 15 Pro (HyperOS 3, xiaomi.eu). En principio debería funcionar en otros dispositivos; si encuentras algún problema, infórmalo en [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues).

## Instalación

1. Descarga el APK desde [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) e instálalo.
2. Activa el módulo en LSPosed. Las siguientes entradas de alcance se seleccionan automáticamente:
   - Marco del sistema (`android`)
   - App de Google (`com.google.android.googlequicksearchbox`), necesaria para “Hey Google con pantalla apagada”
   - Launcher del sistema (`com.miui.home`), necesario en HyperOS para abrir Google deslizando desde una esquina inferior
   - Super XiaoAi (`com.miui.voiceassist`) y Activación por voz de Super XiaoAi (`com.miui.voicetrigger`), necesarias para “Reparar Super XiaoAi”
   - Xiaomi Home (`com.xiaomi.smarthome`), necesaria para “Controlar más dispositivos de Xiaomi Home”
3. Para “Coexistir con Hey Google”, descarga también el módulo complementario (`MultiAssistant_module_v1.2.zip`) desde Releases e instálalo en KernelSU o Magisk.
4. Abre Multi Assistant, activa las funciones que necesites y reinicia el teléfono o la app de Google según indique cada interruptor.

## Limitaciones

- El módulo depende del código interno del marco del sistema, la app de Google y Super XiaoAi, por lo que algunas funciones pueden dejar de funcionar tras actualizaciones del sistema o de las aplicaciones.
- Tras arrancar, a veces la app de Google no empieza a escuchar Hey Google por sí sola. El módulo reinicia automáticamente su proceso de voz, por lo que la activación puede tardar uno o dos minutos en estar disponible después del arranque.
- “Coexistir con Hey Google” modifica la configuración de audio de la plataforma Qualcomm y solo funciona en teléfonos con chips Qualcomm. La partición del sistema no se modifica; al desinstalar el módulo complementario se restaura la configuración original.
- No se recopila ningún dato. El módulo solo se conecta a GitHub para buscar actualizaciones; si desactivas “Buscar actualizaciones automáticamente”, solo cuando las buscas manualmente.

## Compilación

Requiere JDK 17+ y el SDK de Android. Ejecuta `gradle assembleRelease`. Si no hay configuración de firma, se firma con la clave debug. El módulo complementario se empaqueta con `build_module.sh`.

## Licencia

Este proyecto se publica bajo [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) y no está afiliado a Google ni a Xiaomi.
