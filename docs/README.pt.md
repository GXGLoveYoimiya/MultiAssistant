<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · [한국어](README.ko.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · **Português**

Um módulo LSPosed que permite usar vários assistentes de voz ao mesmo tempo: o Hey Google continua funcionando depois que você define outro aplicativo como assistente de voz padrão, inclusive com a tela desligada. No HyperOS global, ele também corrige o Super XiaoAi e permite que ele escute junto com o Hey Google.

O Android permite apenas um assistente de voz padrão por vez. Quando outro aplicativo passa a ser o padrão, o app do Google para de escutar o Hey Google, e alguns telefones também desativam o Hey Google quando a tela está desligada. O HyperOS global (incluindo xiaomi.eu) não oferece suporte ao Super XiaoAi, fazendo com que a instalação, a ativação por voz, o reconhecimento de tela e a seleção circular falhem.

Cada recurso tem seu próprio interruptor. Todos vêm desativados por padrão; ative no módulo o que você precisar.

## Recursos

### Geral

- **Sempre ativar Hey Google**: Mantém o Hey Google funcionando mesmo após trocar o assistente de voz padrão. Deslizar de um canto inferior da tela também abre o Google. Requer reiniciar o telefone.
- **Hey Google com tela desligada**: Alguns aparelhos sem suporte oficial desativam o Hey Google com a tela apagada. Ative para usar com a tela desligada. Requer reiniciar o app do Google.

### HyperOS

- **Corrigir Super XiaoAi**: ROMs globais causam conflito de assinatura ao instalar o Super XiaoAi ou falhas na ativação, reconhecimento de tela e seleção circular. Ative para uso normal. Requer reiniciar o telefone.
- **Coexistir com Hey Google**: Em alguns Xiaomi, ativar o Hey Google desativa a voz do Super XiaoAi. Ative para usar ambos juntos. Requer Root, o módulo complementar KernelSU/Magisk e reiniciar o telefone.
- **Reduzir o envio de dados do Super XiaoAi**: Bloqueia estatísticas de uso, registros e solicitações de anúncios, e não envia quantas vezes você liga para cada contato. O reconhecimento de voz e as respostas continuam usando os servidores da Xiaomi. Reinicie o Super XiaoAi para aplicar por completo.
- **Não enviar os contatos**: Impede que o Super XiaoAi envie seus contatos aos servidores da Xiaomi. Os nomes podem ser reconhecidos com menos precisão ao pedir ligações ou mensagens.
- **Controlar mais dispositivos do Xiaomi Home**: O Super XiaoAi não consegue controlar alguns dispositivos do Xiaomi Home. Ative para controlá-los por voz com plug-ins. Um plug-in é um arquivo JSON sem código; entregue o [guia de plug-ins](PLUGIN.md) (em chinês) a uma IA para criar um para o seu dispositivo. Compatível apenas com dispositivos Bluetooth, com o telefone por perto.

### Outros

- A página Início mostra o status do módulo, o número de recursos ativos, o assistente de voz padrão e as versões do app do Google, do Super XiaoAi e da Ativação por voz do Super XiaoAi. O botão no canto superior direito reinicia o app do Google e o Super XiaoAi.
- A interface está disponível em 11 idiomas. Ela segue o idioma do sistema por padrão, e você pode escolher um manualmente na página Configurações.
- As atualizações são verificadas automaticamente ao abrir o Super XiaoAi ou o app Google, e um aviso aparece quando há uma nova versão. É possível desativar isso ou verificar manualmente na página Configurações.

## Requisitos

- Android 12 ou superior, com acesso Root e LSPosed (ou um framework Xposed compatível)
- O app do Google (testado na versão 17.82)
- Para os recursos do HyperOS: Super XiaoAi e Ativação por voz do Super XiaoAi, instalados por conta própria (testado no Super XiaoAi 7.13.40). “Coexistir com Hey Google” também exige KernelSU ou Magisk.
- Até o momento, testado apenas em um Xiaomi 15 Pro (HyperOS 3, xiaomi.eu). Outros aparelhos devem funcionar em princípio; caso encontre problemas, informe em [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues).

## Instalação

1. Baixe o APK em [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases) e instale-o.
2. Ative o módulo no LSPosed. Os seguintes itens de escopo são selecionados automaticamente:
   - Framework do sistema (`android`)
   - App do Google (`com.google.android.googlequicksearchbox`), necessário para “Hey Google com tela desligada”
   - Launcher do sistema (`com.miui.home`), necessário no HyperOS para abrir o Google deslizando de um canto inferior
   - Super XiaoAi (`com.miui.voiceassist`) e Ativação por voz do Super XiaoAi (`com.miui.voicetrigger`), necessários para “Corrigir Super XiaoAi”
   - Xiaomi Home (`com.xiaomi.smarthome`), necessário para “Controlar mais dispositivos do Xiaomi Home”
3. Para “Coexistir com Hey Google”, baixe também o módulo complementar (`MultiAssistant_module_v1.2.zip`) em Releases e instale-o no KernelSU ou Magisk.
4. Abra o Multi Assistant, ative os recursos necessários e reinicie o telefone ou o app do Google conforme descrito em cada interruptor.

## Limitações

- O módulo depende do código interno do framework do sistema, do app do Google e do Super XiaoAi, portanto alguns recursos podem parar de funcionar após atualizações do sistema ou dos aplicativos.
- Após a inicialização, o app do Google às vezes não começa a escutar o Hey Google por conta própria. O módulo reinicia o processo de voz automaticamente, então a ativação pode levar um ou dois minutos para ficar disponível após ligar o aparelho.
- “Coexistir com Hey Google” altera a configuração de áudio da plataforma Qualcomm e funciona apenas em telefones com chips Qualcomm. A partição do sistema em si não é modificada; desinstalar o módulo complementar restaura a configuração original.
- Nenhum dado é coletado. O módulo só se conecta ao GitHub para verificar atualizações; com “Verificar atualizações automaticamente” desativado, apenas quando você verifica manualmente.

## Compilação

Requer JDK 17+ e o Android SDK. Execute `gradle assembleRelease`. Sem configuração de assinatura, é usada a chave debug. O módulo complementar é empacotado com `build_module.sh`.

## Licença

Este projeto é distribuído sob a licença [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE) e não é afiliado ao Google nem à Xiaomi.
