# Política de Privacidade — PureG Launcher

**Última atualização:** 2026-12-07  
**Aplicação:** PureG Launcher (`io.pureg.launcher`)  
**Responsável:** PureG Dev  
**Repositório / Contacto público:** https://github.com/Barbara83PT/PureGLauncher/issues

---

## 🇵🇹 Português (Portugal)

### 1. Resumo
A **PureG Launcher** é uma launcher para Android TV e Google TV concebida com privacidade desde a origem. A aplicação **não recolhe, não vende, não aluga e não partilha dados pessoais para fins publicitários ou de rastreio**. Não integra SDKs de publicidade, Firebase Analytics, Crashlytics nem telemetria própria.

### 2. Dados guardados estritamente no dispositivo (localmente)
As seguintes definições e preferências são guardadas exclusivamente no armazenamento privado do teu dispositivo (`DataStore` e `SharedPreferences`, com `android:allowBackup="false"`):
- Preferências visuais (tema, idioma, modo de memória, estilo/tamanho de ícones, ecrã de bloqueio);
- Organização de aplicações (favoritos, pastas, aplicações ocultas, ordem personalizada e contadores locais de abertura);
- Remapeamento local de teclas do comando;
- Cidade de meteorologia escolhida e última previsão em *cache*;
- Tokens pessoais opcionais (Simkl OAuth2 e TMDB Read Access Token), guardados **cifrados** através do Android Keystore (`AES/GCM/NoPadding`).

Nenhum destes dados é enviado para servidores da PureG Dev (a PureG Dev não mantém servidores de contas de utilizador).

### 3. Ligações externas opcionais (HTTPS)
Todas as ligações externas utilizam estritamente `HTTPS` (TLS) e só ocorrem para funcionalidades ativas ou configuradas pelo utilizador:
- **Meteorologia e Fundo Dinâmico (Open-Meteo e GeoJS):**
  - Quando o utilizador ativa a meteorologia/fundo dinâmico ou a deteção automática de cidade, a aplicação consulta `https://get.geojs.io/v1/ip/geo.json` (que recebe o endereço IP implícito na ligação HTTPS para devolver uma cidade/coordenadas aproximadas) e `https://api.open-meteo.com` / `https://geocoding-api.open-meteo.com` (cidade e coordenadas aproximadas) para obter a previsão meteorológica. Estes dados são processados efemeramente apenas para mostrar o estado do tempo e o fundo dinâmico.
- **Simkl (`https://api.simkl.com`) — Opcional (*opt-in*):**
  - Apenas se o utilizador iniciar sessão voluntariamente através do código PIN OAuth2 para sincronizar a lista *Continuar a Ver*. O token de acesso é guardado cifrado localmente e usado apenas em pedidos diretos à API da Simkl.
- **TMDB (`https://api.themoviedb.org`) — Opcional (*opt-in*):**
  - Apenas se o utilizador introduzir manualmente o seu próprio token TMDB para enriquecer capas/fundos na secção *Continuar a Ver*.
- **Feed de mensagens pessoais — Opcional (*opt-in*):**
  - Apenas se o utilizador ativar e introduzir um URL HTTPS de um ficheiro `.txt` pessoal.
- **Verificação de atualizações (exclusiva da edição GitHub):**
  - A edição distribuída fora da Google Play Store (GitHub) pode consultar opcionalmente a API de *Releases* do GitHub (`https://api.github.com`) para verificar novas versões. A edição **Google Play Store** não inclui código de atualização nem realiza estes pedidos.

### 4. Permissões sensíveis e finalidade estrita
- **Serviço de Acessibilidade (`AccessibilityService` — `PureGHomeAccessibilityService`):**
  - **Finalidade exclusiva:** Detetar a pressão do botão **Home** (e teclas remapeadas voluntariamente pelo utilizador) para abrir a PureG Launcher.
  - **Garantia técnica:** O serviço declara explicitamente `android:canRetrieveWindowContent="false"`. A aplicação **não consegue ler texto, palavras-passe, mensagens nem conteúdo visual de qualquer ecrã ou aplicação**.
  - **Opcional:** Antes de abrir as definições de Acessibilidade do sistema, é apresentada uma divulgação destacada com opções explícitas de **Aceitar** ou **Recusar**. Se recusares, a launcher continua 100% utilizável.
- **Acesso a Notificações (`NotificationListenerService` — `PureGMediaNotificationListener`):**
  - **Finalidade exclusiva:** Obter o título, artista e capa da sessão multimédia em reprodução através de `MediaSessionManager` para a Ilha de Média e o Ecrã de Bloqueio.
  - A aplicação **não lê, não regista e não envia o conteúdo de notificações pessoais**.
- **Lista de aplicações instaladas (`QUERY_ALL_PACKAGES`):**
  - **Finalidade exclusiva:** Funcionalidade essencial de uma aplicação Launcher (`CATEGORY_HOME` / `CATEGORY_LEANBACK_LAUNCHER`) para listar, categorizar, organizar em pastas e abrir as aplicações instaladas na TV. Esta lista nunca sai do dispositivo.

### 5. Controlo do utilizador e eliminação de dados
Podes gerir ou apagar todos os dados a qualquer momento diretamente na TV:
- Desassociar a conta Simkl, remover o token TMDB ou limpar a cidade nas **Definições** da PureG Launcher;
- Revogar a permissão de Acessibilidade ou de Acesso a Notificações nas **Definições do Android TV**;
- Limpar os dados da aplicação ou desinstalar a PureG Launcher para eliminar permanentemente todas as preferências e tokens locais.

### 6. Privacidade de menores e alterações
A PureG Launcher não recolhe intencionalmente dados pessoais de menores. Eventuais atualizações a esta Política de Privacidade serão publicadas neste documento com a respetiva data de atualização.

---

## 🇬🇧 English

### 1. Summary
**PureG Launcher** is an Android TV and Google TV launcher built with privacy by design. The app **does not collect, sell, rent, or share personal data for advertising or tracking**. It contains no ad SDKs, no Firebase Analytics, no Crashlytics, and no proprietary telemetry.

### 2. Data stored strictly on your device (locally)
The following settings and preferences are stored exclusively in private on-device storage (`DataStore` and `SharedPreferences`, with `android:allowBackup="false"`):
- Visual preferences (theme, language, memory profile, icon style/size, screensaver options);
- App organization (favorites, folders, hidden apps, custom ordering, and local launch counts);
- Local remote-control key remappings;
- Selected weather city and cached forecast data;
- Optional user-provided tokens (Simkl OAuth2 and TMDB Read Access Token), stored **encrypted** using Android Keystore (`AES/GCM/NoPadding`).

None of this data is sent to PureG Dev servers (PureG Dev does not operate user-account servers).

### 3. Optional external network requests (HTTPS)
All external requests strictly use `HTTPS` (TLS) and occur only for features enabled or configured by the user:
- **Weather & Dynamic Wallpaper (Open-Meteo and GeoJS):**
  - When weather/dynamic wallpaper or automatic city detection is enabled, the app queries `https://get.geojs.io/v1/ip/geo.json` (which receives the IP address inherent to the HTTPS request to infer an approximate city/coordinates) and `https://api.open-meteo.com` / `https://geocoding-api.open-meteo.com` (approximate city/coordinates) to retrieve weather forecasts. This data is processed ephemerally solely to render weather and dynamic wallpapers.
- **Simkl (`https://api.simkl.com`) — Optional (opt-in):**
  - Used only if the user voluntarily links a Simkl account via OAuth2 device PIN to sync the *Continue Watching* list. The access token is stored encrypted on-device and sent only to Simkl's API.
- **TMDB (`https://api.themoviedb.org`) — Optional (opt-in):**
  - Used only if the user manually enters their own personal TMDB Read Access Token to enrich artwork in *Continue Watching*.
- **Personal message feed — Optional (opt-in):**
  - Used only if the user enables and enters an HTTPS URL for a personal `.txt` feed.
- **Update checks (GitHub edition only):**
  - The standalone GitHub edition may optionally query the GitHub Releases API (`https://api.github.com`) to check for newer versions. The **Google Play Store** edition excludes all updater code and never performs these requests.

### 4. Sensitive permissions and strict purpose
- **Accessibility Service (`AccessibilityService` — `PureGHomeAccessibilityService`):**
  - **Strict purpose:** Detect the **Home** button (and any remote keys explicitly remapped by the user) to open PureG Launcher.
  - **Technical safeguard:** The service declares `android:canRetrieveWindowContent="false"`. The app **cannot read text, passwords, messages, or visual screen content from any screen or app**.
  - **Optional:** Before opening system Accessibility settings, the app displays a prominent disclosure dialog with explicit **Accept** and **Decline** actions. If declined, the launcher remains 100% usable.
- **Notification Access (`NotificationListenerService` — `PureGMediaNotificationListener`):**
  - **Strict purpose:** Read the active media playback title, artist, and artwork via `MediaSessionManager` for the Media Island and Screensaver.
  - The app **does not read, log, or transmit personal notification content**.
- **Installed apps list (`QUERY_ALL_PACKAGES`):**
  - **Strict purpose:** Core Home Screen / Launcher functionality (`CATEGORY_HOME` / `CATEGORY_LEANBACK_LAUNCHER`) required to list, categorize, organize into folders, and launch installed TV applications. This list never leaves your device.

### 5. User control and data deletion
You can manage or delete all data at any time directly on your TV:
- Disconnect Simkl, clear your TMDB token, or remove your weather city inside PureG Launcher **Settings**;
- Revoke Accessibility or Notification Access permissions in **Android TV Settings**;
- Clear app data or uninstall PureG Launcher to permanently delete all local preferences and encrypted tokens.

### 6. Children's privacy and policy updates
PureG Launcher does not knowingly collect personal information from children. Any updates to this Privacy Policy will be published in this document with an updated revision date.
