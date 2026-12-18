# PureG Launcher (ALPHA)

Launcher moderna, modular e leve para **Android TV** e **Google TV**, desenvolvida em **Kotlin** com **Jetpack Compose for TV** e otimizada para funcionar com fluidez mesmo em equipamentos com **2 GB de RAM ou menos**.

---

## Temas Visuais Exclusivos

A PureG Launcher oferece **3 estilos visuais exclusivos** (selecionáveis logo no assistente inicial ou em **Definições → Aparência**):

- **TV Material (Google TV):** superfícies escuras em ardósia, foco limpo com contorno branco/ice nítido e leitura confortável a 2–3 metros.
- **Liquid Glass / tvOS:** camadas translúcidas de vidro com reflexos especulares subtis e profundidade sobre o wallpaper dinâmico.
- **Nothing OS:** estética minimalista de alto contraste monocromático, tipografia técnica monoespaçada e destaque único PureG Pink.

---

## Assistente de Configuração Inicial

Na primeira abertura, um assistente de 4 passos prepara a launcher de forma simples e compatível com a Google Play Store (sem necessidade de ADB):

1. **Idioma da interface** (suporte para 43 idiomas oficiais Android TV / Google TV).
2. **Estilo visual** com pré-visualização imediata entre os 3 temas.
3. **Localidade e meteorologia** (deteção automática ou pesquisa manual da cidade).
4. **Fixar o botão Home do comando** através do serviço oficial de Acessibilidade do Android TV, com aviso transparente de privacidade.

---

## Wallpaper Dinâmico em Tempo Real

- **92 cenas Full HD (`1920×1080`)** em formato `.webp` otimizado (`4 estações × 23 condições meteorológicas`, dia e noite).
- **Sol e Lua em tempo real** alinhados à linha do horizonte, com **8 fases lunares** reais e reflexo ondulado na superfície da água.
- **Modo «Só o céu no Início»** com transição suave para o protetor de ecrã (`DreamService`).

---

## Funcionalidades Principais

- **Otimização automática para pouca RAM (`<= 2 GB`):** deteção automática do perfil de memória do equipamento, cache de imagens Coil controlada e opção manual de **Modo Ultra-Leve**.
- **Ecrã Inicial (Início):**
  - Barra superior com relógio, meteorologia e **Ilha Dinâmica / A Tocar Agora** (`MediaSessionManager` / `NotificationListenerService`);
  - Prateleira personalizável de aplicações favoritas (forma e tamanho dos ícones configuráveis);
  - Área modular de *widgets* com validação criptográfica `SHA-256` e `protectionLevel="signature"`.
- **Continuar a Ver:** integração com `TvContractCompat.WatchNextPrograms` para retomar séries e filmes rapidamente.
- **Aplicações:** organização automática por fonte de instalação, categorias, pesquisa, ordenação manual e menu de contexto por pressão longa no botão OK.
- **Definições e Rede:** gestão de DNS Privado, deteção automática Android TV vs. Android Box, proteção de ecrã e atualizador OTA integrado via GitHub com verificação obrigatória de integridade `SHA-256`.

---

## Internacionalização (i18n)

- Base em inglês (`app/src/main/res/values/strings.xml`) e tradução completa em português europeu (`app/src/main/res/values-pt-rPT/strings.xml`), com suporte para **43 locales** oficiais Android TV.
- Verificação de paridade de chaves XML:

```bash
python3 tools/i18n_sync.py --check
```

---

## Edições (`Product Flavors`)

O projeto gera duas edições limpas a partir da mesma base de código:

| Flavor | Destino | Diferenças |
| :--- | :--- | :--- |
| **`playStore`** | Google Play Store | Sem `REQUEST_INSTALL_PACKAGES`, sem atualizador OTA externo e sem ponte para APKs externos. |
| **`github`** | GitHub Releases / instalação direta | Inclui o atualizador OTA integrado via GitHub (com verificação `SHA-256`) e ponte opcional autenticada por assinatura. |

---

## Compilação Local

### Requisitos

- **JDK 21**
- **Android SDK** com `compileSdk = 36` (`minSdk = 26`, `targetSdk = 36`)

### Testes unitários

```bash
./gradlew :app:testGithubDebugUnitTest :app:testPlayStoreDebugUnitTest
```

### Compilar APKs / AAB

```bash
# Versões de depuração
./gradlew :app:assembleGithubDebug :app:assemblePlayStoreDebug

# Versões finais (requer configuração de assinatura release)
./gradlew :app:assembleGithubRelease :app:assemblePlayStoreRelease

# Android App Bundle para Google Play Store
./gradlew :app:bundlePlayStoreRelease
```

### Assinatura `release`

O `app/build.gradle.kts` procura automaticamente a configuração de assinatura pela seguinte ordem:

1. Variáveis de ambiente: `PURE_G_KEYSTORE`, `PURE_G_KEYSTORE_PASS`, `PURE_G_KEY_ALIAS` e `PURE_G_KEY_PASS`;
2. Ficheiro definido em `PURE_G_SIGNING_PROPS` ou `signing.properties` na raiz do projeto (ignorado pelo Git) com as chaves `storeFile`, `storePassword`, `keyAlias` e `keyPassword`.

---

## Instalação Local em Android TV (exemplo com IP fictício)

```bash
adb connect 192.0.2.10:5555
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n io.pureg.launcher/.MainActivity
```
