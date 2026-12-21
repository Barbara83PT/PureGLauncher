<p align="center">
  <img src="docs/assets/pureg-logo.png" alt="PureG Launcher" width="200" />
</p>

<h1 align="center">PureG Launcher</h1>

<p align="center">
  Launcher moderna, modular e leve para <strong>Android TV</strong> e <strong>Google TV</strong>, concebida em Kotlin + Jetpack Compose for TV para oferecer uma experiência fluida mesmo em boxes e televisões com <strong>2 GB de RAM ou menos</strong>.
</p>

<p align="center">
  <a href="https://github.com/Barbara83PT/PureGLauncher/releases/latest"><img src="https://img.shields.io/badge/versão-v1.0.0.1-E6007A?style=flat-square" alt="Versão v1.0.0.1" /></a>
  <a href="https://github.com/Barbara83PT/PureGLauncher/actions/workflows/build.yml"><img src="https://github.com/Barbara83PT/PureGLauncher/actions/workflows/build.yml/badge.svg" alt="Estado CI" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licença-GPL--3.0-blue?style=flat-square" alt="Licença GNU GPL-3.0" /></a>
  <img src="https://img.shields.io/badge/Android%20TV-API%2026%2B-3DDC84?style=flat-square" alt="Android TV API 26+" />
  <img src="https://img.shields.io/badge/idiomas-43-informational?style=flat-square" alt="43 Idiomas" />
</p>

<p align="center">
  <img src="docs/assets/pureg-banner.png" alt="Banner Oficial PureG Launcher" width="520" />
</p>

---

## 3 Temas Exclusivos (Automático / Dia / Noite)

Escolhe o estilo que melhor combina com a tua sala, com iluminação **Automática (Dia/Noite)**, **Dia** ou **Noite**:

| PureG Material | PureG Glass | PureG Nothing |
| :---: | :---: | :---: |
| <img src="docs/assets/theme-material.webp" alt="PureG Material" width="260" /> | <img src="docs/assets/theme-glass.webp" alt="PureG Glass" width="260" /> | <img src="docs/assets/theme-nothing.webp" alt="PureG Nothing" width="260" /> |
| Visual limpo inspirado na Google TV, barra superior alinhada à esquerda e leitura confortável à distância. | Painéis translúcidos estilo tvOS, barra centrada e pílula de foco luminosa sobre o céu dinâmico. | Estética monocromática de alto contraste, densidade *dot-matrix*, relógio 5×7 e módulos bento no Início. |

---

## Wallpaper Dinâmico em Tempo Real

Paisagens Full HD reais que acompanham as **4 estações do ano**, as **condições meteorológicas** da cidade escolhida manualmente (Open-Meteo com sugestões automáticas em tempo real — zero permissões de localização e zero geolocalização por IP) e a posição do Sol e da Lua em **5 patamares fixos**, com reflexo na água, **relâmpagos** em tempestades, **camada festiva de Natal** opcional (`Auto 1 dez – 6 jan` / `Ligado` / `Desligado`) e **8 fundos estáticos** alternativos.

| Dia | Pôr do Sol | Noite com Neve |
| :---: | :---: | :---: |
| <img src="docs/assets/wallpaper-day.webp" alt="Wallpaper Dia" width="260" /> | <img src="docs/assets/wallpaper-sunset.webp" alt="Wallpaper Pôr do Sol" width="260" /> | <img src="docs/assets/wallpaper-night.webp" alt="Wallpaper Noite" width="260" /> |

---

## Funcionalidades Reais

- **Ecrã Inicial (Início):**
  - **Relógio e Meteorologia clicáveis:** abre a previsão meteorológica completa em ecrã inteiro (**24 horas + 7 dias**) ou o seletor de cidade com **sugestões automáticas** quando ainda não há cidade definida («Definir cidade»).
  - **Ilha Dinâmica Multimédia:** apresenta a faixa/vídeo em reprodução na barra superior (controlos rápidos de reprodução e abertura da app), acompanhada por indicador discreto de **Rede** (Ethernet / Wi-Fi / Offline), botão rápido de **VPN** e atalho para a **Google Play Store**.
  - **Mensagem Pessoal opcional:** cartão no Início alimentado por um link `.txt` HTTPS pessoal ou **GitHub Gist** (suporta diretivas `AVISO:`, `SURPRESA:` e datas `DATA DD-MM:`, com leitura em diálogo e cache offline).
  - **Favoritas personalizáveis:** fixa as tuas apps preferidas, escolhe entre **5 formas** e **3 tamanhos de ícones**, realce por cor dominante do ícone, opção de ocultar nomes no Início e reordenação direta.
- **Continuar a Ver:**
  - **Prateleiras horizontais organizadas por serviço/stream** nos 3 temas (Material, Glass e Nothing), com suporte para cartões `16:9` ou `2:3`, cartão *Hero* e *backdrop edge-to-edge*.
  - Integração com **Simkl** (login por código QR/PIN e escolha da app destino: Automático, Stremio, Jellyfin, Kodi ou Pesquisa Android TV) e enriquecimento opcional de capas via **TMDB**.
  - Ativação individual de serviços de streaming e canais de sugestões.
- **Aplicações:**
  - Grelha com **Pastas de Aplicações**, gestão de **Aplicações Ocultas**, **Modo Mover** com foco contínuo e menu de contexto por pressão longa no botão **OK** (Abrir, Favorito, Mover, Mover para pasta, Ocultar, Info da app e Desinstalar).
- **Botão Home & Remapeamento de Comando:**
  - Serviço oficial de Acessibilidade (`canRetrieveWindowContent="false"`) para fixar o botão **Home** em **Android TV**, **Google TV**, **Sony**, **TCL**, **Xiaomi** e **Fire TV** sem precisar de PC.
  - **Remapeamento de teclas** com suporte a **toque simples, duplo toque e toque longo** e modo de aprendizagem de teclas físicas.
- **Protetor de Ecrã (`DreamService`):**
  - Adaptado aos 3 temas em Dia/Noite, com pré-visualização imediata e toggles individuais para **Horas**, **Dia da Semana**, **Meteorologia** e **A Tocar Agora**.
- **Desempenho para `<= 2 GB RAM`:**
  - Perfis de memória (**Automático / Equilibrado / Ultra-Leve**) com otimização automática para boxes modestas e botão **Limpar cache e reiniciar** nas definições avançadas.
- **Ecossistema, Atualizações & Apoio:**
  - **Ponte PureG Clean Debloat** (integração AIDL por assinatura para permissões de *Watch Next* e restauro da launcher original).
  - **Atualizador integrado via GitHub:** verificação automática a cada 24h com cache `ETag`, validação de integridade/assinatura e ponte HTTP local com PIN de 6 dígitos para colar um GitHub PAT a partir do telemóvel.
  - **43 Idiomas** oficiais Android TV e **Doações QR (€ / $)** em *Definições → Avançado & Sobre*.

---

## Transferir e Instalar

Transfere o APK oficial mais recente e o ficheiro `SHA256SUMS` na página de **[Releases no GitHub](https://github.com/Barbara83PT/PureGLauncher/releases/latest)**.

> **Importante — Instalação limpa para quem vem da série `0.x`:** a versão **`v1.0.0.1`** recomeça o `versionCode` em **`1`**. Se tiveres uma versão `0.x` instalada na TV ou box, **desinstala primeiro a versão anterior** antes de instalar a `v1.0.0.1`.

### Verificar integridade e instalar via ADB (IP fictício de exemplo)

```bash
# 1. Verificar o hash SHA-256 do APK transferido
sha256sum -c SHA256SUMS --ignore-missing

# 2. Ligar à TV/Box (substitui pelo IP local do teu equipamento) e instalar
adb connect 192.0.2.10:5555
adb install -r PureGLauncher-github-release.apk
adb shell am start -n io.pureg.launcher/.MainActivity
```

---

## Documentação e Compilação

- **[Guia de Utilização e Definições (`docs/GUIDE.md`)](docs/GUIDE.md)** — mapa completo das 5+1 secções de Definições, sintaxe do feed `.txt` da Mensagem Pessoal, Simkl/TMDB, remapeamento de teclas e ponte Clean Debloat.
- **[Guia de Instalação (`docs/INSTALL.md`)](docs/INSTALL.md)** — instalação via Downloader, pen USB ou ADB, migração limpa a partir de `0.x` e ativação do Botão Home no Android TV 13/14+.
- **[Registo de Alterações (`CHANGELOG.md`)](CHANGELOG.md)** · **[Política de Privacidade (`PRIVACY_POLICY.md`)](PRIVACY_POLICY.md)** · **[Segurança (`SECURITY.md`)](SECURITY.md)** · **[Contribuir (`CONTRIBUTING.md`)](CONTRIBUTING.md)**

### Compilar localmente (JDK 21 + Android SDK `compileSdk = 36`)

```bash
python3 tools/i18n_sync.py --check
./gradlew :app:testGithubDebugUnitTest :app:lintGithubDebug
./gradlew :app:assembleGithubRelease
```

---

## Licença

Distribuído sob a licença **GNU General Public License v3.0 (GPL-3.0)** — consulta [LICENSE](LICENSE).
