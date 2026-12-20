# Guia de Instalação — PureG Launcher (`v1.0.0.1`)

Este guia cobre todas as formas de instalar e configurar a **PureG Launcher `v1.0.0.1`** em Smart TVs **Android TV** e boxes **Google TV** (Android 8.0 / API 26 ou superior).

---

## Aviso Importante — Instalação Limpa (Migração de versões `0.x`)

A versão **`v1.0.0.1`** inaugura a linha de lançamento `1.x` com `versionCode = 1`.
Se tiveres instalada qualquer versão anterior da série `0.x`:

1. Desinstala primeiro a versão antiga nas **Definições do Android TV → Aplicações → PureG Launcher → Desinstalar** (ou por ADB: `adb uninstall io.pureg.launcher`).
2. Instala de seguida o APK oficial `PureGLauncher-github-release.apk` da **`v1.0.0.1`**.

---

## 1. Transferir o APK Oficial

Obtém sempre o APK e o ficheiro `SHA256SUMS` diretamente na página oficial de **[Releases no GitHub](https://github.com/Barbara83PT/PureGLauncher/releases/latest)**.

Para verificar a integridade no computador antes de instalar:

```bash
sha256sum -c SHA256SUMS --ignore-missing
```

---

## 2. Métodos de Instalação

### Opção A — Diretamente na TV com a app *Downloader*
1. Instala a aplicação **Downloader** a partir da Google Play Store na tua TV/box.
2. Nas Definições do Android TV, permite a instalação de aplicações desconhecidas para o **Downloader** (*Definições → Aplicações → Segurança e restrições → Fontes desconhecidas*).
3. Abre o **Downloader**, introduz o link direto do ficheiro `PureGLauncher-github-release.apk` da release `v1.0.0.1` e segue o instalador no ecrã.

### Opção B — Através de Pen USB
1. Copia `PureGLauncher-github-release.apk` para uma pen USB formatada em FAT32/exFAT.
2. Liga a pen à TV ou box e abre-a com um gestor de ficheiros (ex.: *FX File Explorer* ou *X-plore*).
3. Autoriza «Fontes desconhecidas» para o gestor de ficheiros se pedido e seleciona o APK para instalar.

### Opção C — A partir do Computador via ADB (IP fictício de exemplo)
1. Ativa as **Opções de programador** na TV/box (*Definições → Sistema → Acerca → premir 7 vezes em Número de compilação*) e liga a **Depuração USB / Depuração de rede**.
2. No computador, liga ao IP local da TV/box e instala o APK:

```bash
adb connect 192.0.2.10:5555
adb install -r PureGLauncher-github-release.apk
adb shell am start -n io.pureg.launcher/.MainActivity
```

---

## 3. Ativar o Botão Home (Android TV 13 / 14+)

No primeiro arranque, o **Assistente Inicial (3 passos)** ajuda-te a configurar idioma, tema, botão Home e favoritas.

Em equipamentos com **Android TV 13, 14 ou superior** (como Google TV Streamer ou Chromecast com Google TV), o Android bloqueia por omissão o serviço de Acessibilidade de APKs instalados manualmente (*«Definição restrita»*):

1. Abre **Definições do Android TV → Aplicações → PureG Launcher** (podes usar o atalho **Abrir Info da App** dentro de *Definições → Geral & Sistema* na própria PureG Launcher).
2. Desce até ao fundo do ecrã de informações da app e seleciona **Permitir definições restritas**.
3. Volta a **Definições do Android TV → Sistema → Acessibilidade → PureG Launcher** e ativa o serviço **Botão Home**.

> O serviço declara `android:canRetrieveWindowContent="false"`, o que garante tecnicamente que a PureG Launcher **nunca** lê texto, palavras-passe nem conteúdo visual de outras aplicações.

---

## 4. Atualizações Futuras

Depois de instalada a `v1.0.0.1`, a PureG Launcher verifica automaticamente novas releases no GitHub a cada 24 horas (e manualmente em **Definições → Avançado & Sobre → Atualizações**), validando a integridade e a assinatura do APK antes de instalar.
