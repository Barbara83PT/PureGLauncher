# Registo de Alterações (Changelog)

Todas as alterações relevantes da **PureG Launcher** são documentadas neste ficheiro.

## [1.0.0.30] - 2026-12-28

- **Estabilidade do servidor local de fotos e CI:** corrigida condição de corrida em `LocalPhotoUploadServer` (publicando `UploadServerState.Applied` antes de enviar `HTTP/1.1 200 OK`) e reforçada a visibilidade thread-safe em `LocalPhotoUploadServerTest`.

## [1.0.0.29] - 2026-12-28

- **Instalação direta do PureG Clean Debloat na Bridge:** transferência e instalação em fluxo único dentro do painel *Ligação PureG Clean Bridge* via GitHub Releases público (`Barbara83PT/PureGCleanDebloat`) com barra de progresso, validação *fail-closed* (SHA-256, `packageName`, assinatura compatível com Android 8–16+), fallback em Código QR (`PureGQrWriter`), revalidação automática no `ON_RESUME` e correção do subtítulo dinâmico da Bridge;
- **Sincronização automática de aparência via AIDL:** propagação do tema ativo (Material, Glass, Nothing) e modo Dia/Noite para o `PureG Clean Debloat` (`syncAppearance` e `EXTRA_THEME_PROFILE`);
- **Paridade i18n:** 20 novas chaves traduzidas nos 43 locales oficiais.

## [1.0.0.28] - 2026-12-28

- **Auto-Updater (preservação de `ACCESS_RESTRICTED_SETTINGS` no Android 13/14+):** invertida a prioridade de instalação OTA em `ApkSelfInstaller.kt` e `PackageInstallerSpec.kt` para usar `PackageInstaller.Session` com `PACKAGE_SOURCE_STORE` como fluxo primário (evitando que o instalador do sistema grave `packageSource=3` / `LOCAL_FILE` e volte a bloquear a Acessibilidade), mantendo `Intent.ACTION_VIEW` via `FileProvider` como *fallback* automático caso a sessão falhe, com testes unitários atualizados em `PackageInstallerSessionTest.kt`.

## [1.0.0.27] - 2026-12-28

- **Atualizações GitHub em fluxo único:** entrada direta no progresso com barra de download (MB/velocidade), etapas `VERIFYING_SHA256` e `WAITING_INSTALLER`, minimização para segundo plano sem perder estado e cancelamento limpo;
- **Auto-transferência fail-closed e rastreabilidade:** toggle persistido de transferência automática (com `versionCode` estritamente superior e SHA-256 obrigatória), indicação «A atualizar para a versão X», banner/histórico pós-OTA («Atualizado de vA para vX») e paridade nos 43 locales.

## [1.0.0.26] - 2026-12-28

- **Correção da máscara radial da Lua:** corrigidas as paragens de `MOON_SPRITE_MASK_STOPS` em `SkyWeatherRecipes.kt` de `[0.00f, 0.38f, 0.47f, 0.62f]` para `[0.00f, 0.80f, 0.90f, 0.98f]` (em unidades de `half = sidePx * 0.5f`), preservando integralmente o limbo lunar (`389/512 ≈ 0.76`) e o terminador de todas as fases (incluindo Minguante Gibosa 78%) sem cortes nem exposição do disco de oclusão de estrelas, com novo teste unitário em `MinimalSkyTest.kt`.

## [1.0.0.25] - 2026-12-28

- **Refinamento visual dos temas Material, Glass e Nothing (Modos Dia e Noite):** ajustadas opacidades, bordas e contrastes no Início, Aplicações, Continuar a Ver e Protetor de Ecrã; corrigidos *padding* das pílulas e *scrim* inferior em *Continuar a Ver* no Modo Dia; uniformizados os badges de favorito e o botão de apps ocultas; adicionado ícone meteorológico na pílula inferior do protetor de ecrã.

## [1.0.0.24] - 2026-12-28

- **Remoção completa do Simkl:** eliminada a integração, diálogos, preferências e prateleira Simkl de *Continuar a Ver* (mantendo integralmente o Watch Next nativo e capas de cinema com TMDB opcional), com limpeza de `SIMKL_CLIENT_ID`, ProGuard e renomeação para `PureGQrWriter`;
- **Reorganização do menu de Definições (Material, Glass e Nothing):** reset automático de scroll para o topo ao trocar de categoria na barra lateral; *Fundo Estático Base* oculto quando o Wallpaper Dinâmico está ativo; novo atalho direto «Definir como Protetor de Ecrã do sistema» sob *PureG Dream*; subcabeçalho *Meteorologia* dedicado; *Escala marcada no foco D-Pad* movida para *Aparência & Início*; *Voltar à Launcher Stock* movido para *Botão Home & Launcher Original*; *Mensagem Diária* movida para *Avançado & Sobre* (em 4 subsecções claras); remoção dos cartões redundantes em *Geral & Sistema* e do toggle full-bleed em *Continuar a Ver* (agora ativo por defeito), com paridade verificada nos 43 locales.

## [1.0.0.23] - 2026-12-28

- **Auto-Updater (compatibilidade Android 9 / API 28 e ROMs OEM):** adicionada estratégia progressiva de leitura de certificados em `ApkSigningVerificationSpec` / `ApkSelfInstaller` (`GET_SIGNING_CERTIFICATES` → `GET_SIGNING_CERTIFICATES | GET_SIGNATURES` → `GET_SIGNATURES`), corrigindo o bug do framework Android 9 onde `getPackageArchiveInfo()` devolvia `signingInfo = null` e abortava silenciosamente a atualização OTA, preservando verificação *fail-closed* e o comportamento imediato em Android 10–16+, com registo explícito do motivo em logcat caso a validação falhe.

## [1.0.0.22] - 2026-12-28

- **Ilha «Tocar Agora» (correção de `BAL_BLOCK` no Android 14+ e foco):** prioridade ao lançamento direto pela `Activity` visível (`NowPlayingSourceLauncher`), mantendo `sessionActivity` como fallback com `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` (API 34+); sincronização de foco após expansão (`withFrameNanos`), restauro para `collapsedFocusRequester` em falha e feedback de erro em `onVpnClick`;
- **Tecla Voltar determinística nas Definições (`SettingsBackPolicy`):** 1.º toque no painel direito devolve foco à barra lateral e 1 toque na barra lateral (ou após troca de tema Material/Glass/Nothing) fecha imediatamente para o Início, com guarda de 350 ms para evitar abrir acidentalmente o protetor de ecrã;
- **Correções visuais de UI:** chips de «Forma dos Ícones» com altura uniforme e largura adaptativa sem corte de texto, diálogo «Divulgação do Serviço de Acessibilidade» compacto e totalmente legível sem truncagem, e cápsula translúcida de alto contraste na barra superior em «Modo de Iluminação: Dia».

## [1.0.0.21] - 2026-12-28

- **Refinamento visual do Sol (DSLR circular):** removidos os raios geométricos visíveis em TVs grandes (`drawAnimatedSunRays`), substituídos por disco solar ~25% mais compacto e dupla corona atmosférica puramente circular com máscara exponencial, `isDither = true` e `SolarCoronaShaderCache` pré-alocado, preservando oclusão real atrás das nuvens;
- **Animações contínuas sem saltos (nuvens, neblina e precipitação):** corrigido o *wrap* da esteira contínua para ocorrer 100% fora do ecrã (`P = 1.6 * W`, `D = W + P`) com máscara calibrada à sobreposição real (`0.1875`), substituído o relógio em `Float` com módulo `% 14_400f` por acumulador monotónico em `Double` chaveado apenas em `(isAnimated, lifecycleOwner)` com pausa limpa em `ON_STOP`;
- **Media Pill 60 FPS (`SmoothGpuMarqueeText`):** substituído o `basicMarquee` por deslocação subpixel 100% em GPU (`graphicsLayer { translationX }`), loop contínuo sincronizado entre título e subtítulo após pausa inicial de 1.5s, *fading edge* suave de `14.dp` e pausa automática em `ON_STOP` nos 3 temas (Material, Glass e Nothing);
- **Otimização global para 60 FPS (zero alocações por frame):** introduzido `WeatherDrawScratch` nos motores do céu e foto personalizada (`SkyWeatherRecipes`, `MinimalSkyWallpaperLayer`, `CustomPhotoWeatherLayer`) para reutilizar `ColorMatrix`, `ColorFilter`, `Xfermode`, `Matrix` e shaders unitários com `isDither = true`; completados `key` e `contentType` estáveis em todas as listas `Lazy*` da UI e eliminadas alocações de `.indices.toList()` em `RemoteRemapDialog`;
- **Protetor de ecrã unificado na tecla Voltar:** extraído `PureGAmbientScreensaverContent` partilhado entre a tecla Voltar no ecrã inicial (`PureGScreensaverOverlay`) e o protetor de ecrã do sistema (`PureGDreamService`), eliminando a barra inferior antiga e a sobreposição de títulos longos (com `SmoothGpuMarqueeText` e limites de largura nas pílulas).

## [1.0.0.20] - 2026-12-28

- **Novo motor meteorológico (10 climas / 28 códigos WMO + 10 fases animadas):** mapeamento completo dos 28 códigos Open-Meteo WMO para 10 climas visuais (`CLEAR`, `PARTLY_CLOUDY`, `OVERCAST`, `FOG`, `LIGHT_RAIN`, `HEAVY_RAIN`, `SHOWERS`, `SNOW`, `THUNDERSTORM`, `THUNDERSTORM_HAIL`) com retrocompatibilidade automática de preferências antigas; hierarquia física em dois `Canvas` isolados (estrelas e Sol/Lua sempre atrás das nuvens com oclusão real e máscara circular limpa, esteira contínua unidirecional para nuvens e neblina, gradientes com `isDither = true`, *color grading* por fase, granizo dedicado pré-alocado em `THUNDERSTORM_HAIL`, relâmpago multi-pulso com clarão reativo em `Animado`, estrelas cadentes espaçadas fora da zona da Lua e corona/raios solares difusos); alinhado no Modo A, Modo B (Foto Personalizada) e Screensaver (`PureGDreamService`), nos perfis `Estático` (≤ 2 GB) e `Animado` (> 2 GB), com paridade nos 43 locales.
- **Auto-Updater (`ACTION_VIEW` via `FileProvider`):** instalação OTA passa a invocar o instalador nativo do sistema via `FileProvider` dedicado ao flavor GitHub, mantendo `PackageInstaller.Session` como fallback automático em caso de indisponibilidade.
- **Arranque limpo dos Favoritos:** eliminado o flash inicial de «Sem Aplicações Fixadas» no arranque a frio nos 3 temas (Material, Glass e Nothing) até o DataStore e o catálogo de apps terminarem a primeira leitura.

## [1.0.0.19] - 2026-12-28

- **Auto-Updater (`ACTION_VIEW` via `FileProvider`):** a instalação OTA passa a invocar o instalador nativo do sistema através de um `FileProvider` dedicado exclusivamente ao flavor GitHub (com `ClipData` e permissões URI), mantendo `PackageInstaller.Session` como fallback automático em caso de indisponibilidade.
- **Arranque limpo dos Favoritos:** eliminado o flash inicial de «Sem Aplicações Fixadas» no arranque a frio nos 3 temas (Material, Glass e Nothing), reservando a altura real da dock até a primeira leitura do DataStore e do catálogo de aplicações instaladas ficar concluída.

## [1.0.0.18] - 2026-12-28

- **Segurança e integridade:** sanitização unificada de *deep links* em «Continuar a Ver» (bloqueio de *intent injection*, limpeza de `selector` e permissões URI e suporte seguro a `android-app://`), rejeição de transferências truncadas no Auto-Updater antes da verificação SHA-256 e validação estrita de tags `v*` e assinatura no pipeline de release.
- **Memória (≤ 2 GB RAM) e estabilidade:** libertação automática dos bitmaps de wallpaper e backdrop em `ON_STOP` (reduzindo 25–60 MB em segundo plano), ativação de bitmaps `HARDWARE` no Coil com cache unificada, reação imediata a alterações de hora/fuso horário/idioma do sistema, limpeza thread-safe no `NowPlayingRepository` e concorrência multi-socket limitada com timeout no servidor de envio de fotos via QR.
- **Navegação D-pad, RTL e astronomia:** correção de foco após deslocação horizontal e acesso direto à barra de ações em «Continuar a Ver» nos 3 temas, correção do modo «Mover aplicação» em idiomas RTL, polimento de foco nos diálogos e nas Definições, e suporte rigoroso a Sol da Meia-Noite e Noite Polar em latitudes altas.
- **Internacionalização (43 idiomas):** eliminação de 314 vazamentos de Português nos 40 locales não-PT, tradução de mais de 8 300 entradas em falta nos 41 locales (incluindo `pt-rBR` e atualização dos nomes oficiais dos temas `PureG Material`, `PureG Glass` e `PureG Nothing`) e guardas bloqueantes anti-vazamento em `tools/i18n_sync.py`.

## [1.0.0.17] - 2026-12-27

- **Novo motor de Céu Dinâmico Full HD (Modo A):** arquitetura fotográfica limpa e 100% offline com 25 assets WebP (2,8 MB no total), 10 fases contínuas de céu ao longo de 24h, Sol ótico com `sunBreakthrough` através de nuvens/neblina, 7 fases lunares reais com `moonBreakthrough` em noites nubladas, transições sincronizadas sem *pop-in* e zero efeitos de vidro.
- **Modo Foto Personalizada alinhado (Modo B):** overlays meteorológicos fotográficos consistentes (incluindo distinção `STORM_DRY` vs. `STORM_WET`), escurecimento crepuscular gradual (`smoothstep`), brilho solar orientado de manhã para a tarde e fallback automático com limpeza de metadados e aviso breve caso a foto fique indisponível.
- **Desempenho e memória (≤ 2 GB vs. > 2 GB RAM):** perfil **Estático Otimizado (720p)** para boxes ≤ 2 GB com chuva, trovoada e neve visíveis sem loops contínuos e carregamento prioritário da chapa base no arranque a frio; perfil **Animado Fluido (1080p)** em > 2 GB; `PureGDreamService` alinhado com descodificação isolada sem limpar a cache do Launcher e amostragem real quantizada (2°) no `WallpaperBackdropSampler`.
- **Suporte global, legibilidade e limpeza:** orientação lunar correta no Hemisfério Sul com deteção offline de hemisfério via `ZoneId`, scrim superior estendido e reforçado em céus muito claros (meio-dia, neve e neblina) e remoção dos antigos cenários estáticos pesados, badges sazonais antigos e modo natalício legado.

## [1.0.0.15] - 2026-12-24

- **Sol diurno mais natural e integrado no céu:** corrigido o aspeto amarelado e o halo turvo em manhãs claras de inverno; durante o dia o Sol passa a apresentar núcleo branco limpo, brilho suave e reflexo equilibrado na água, mantendo os tons dourados reservados ao nascer e ao pôr do sol.

## [1.0.0.14] - 2026-12-24

- **Fundos dinâmicos em Full HD (1920×1080):** todos os 160 cenários e máscaras do céu e da água atualizados para resolução Full HD nativa (1:1 com a interface Android TV), com maior nitidez na cabana, montanhas, neve e estrelas em TVs 1080p e 4K.
- **Refinamento visual das cenas noturnas:** removido o clarão residual no horizonte das noites limpas, corrigidos reflexos anómalos na cascata da Primavera e no lago de Verão e restaurada a continuidade das luzes nos degraus das noites secas da Primavera.

## [1.0.0.13] - 2026-12-23

- **Fundo dinâmico mais nítido em TVs Full HD e 4K:** máscaras do céu e da água carregadas em resolução nativa e filtragem de alta qualidade em hardware compatível (mantendo o modo Ultra Leve otimizado para boxes mais modestas).
- **Aplicação mais leve e limpa:** removidos componentes antigos já sem uso (antiga ponte/cofre de tokens da OTA, preferências antigas e dependências desnecessárias — menos ~2 700 linhas de código).
- **Melhorias de estabilidade:** estado da permissão de *Continuar a Ver* via CleanYourTV sincronizado corretamente e foco inicial do modal Clean Debloat mais consistente.

## [1.0.0.12] - 2026-12-23

- **Atualizações mais claras:** novo ecrã de atualizações sem cortes no topo nem no fundo, novidades legíveis com scroll pelo comando, rodapé numa única linha e remoção da «Configuração Avançada» redundante.
- **Menus e diálogos adaptados a 720p e 1080p:** corrigidos cortes e larguras em Definições, remapeamento do comando, pastas, Doações, Simkl e ecrã inicial de configuração.
- **Navegação D-Pad e scroll mais suaves:** transição gradual nas margens das listas, leitura completa de mensagens e políticas com o comando e regresso consistente do foco ao fechar diálogos.
- **Consistência visual nos 3 temas:** foco unificado no Glass Noite, diálogos com painéis nativos em Glass e Nothing, Nothing 100% monocromático, modo Ultra Leve respeitado e selos de estado sem cortar subtítulos.
- **Limpeza geral:** removida a opção duplicada de Notificações Multimédia em Fundo & Ecrã e simplificadas várias descrições nos 43 idiomas.

## [1.0.0.11] - 2026-12-23

### Renderização Lunar Refinada — Céu Noturno Profundo em TV
- **Remoção do véu esbranquiçado global de luar:** eliminada a sobreposição `drawStageMoonLightBath` (que aplicava até `10%` de `#DCEBFF` em ecrã inteiro sem recorte `skyMaskBitmap`), preservando os pretos profundos do céu estrelado, da encosta e da cabana.
- **Halo lunar curto com queda exponencial:** reduzido o raio do halo exterior de `3.4×` para `1.85×` do disco lunar, cor ajustada para `#C8DCF2` com pico `0.13f` e curva de queda rápida (`colorStops` até `0%` em `1.85×`), mantendo as estrelas nítidas bem junto à Lua.
- **Luminância equilibrada e mares lunares subtis:** disco interpolado por `illumination` (Lua Cheia mais calma `#DEE5EF` → `#C3CDD9` → `#A2B0C4` sem *blooming* em painéis de TV reais; Crescente/Minguante mantém nitidez `#EDF2F8`), com 3 mares lunares estritamente recortados por `clipPath(litPath)` e Lua Nova (`phaseIndex == 0`) totalmente sem halo nem reflexo.
- **Reflexo lunar na água mais estreito e natural:** em noites com Lua (`isLunar = true`, mantendo o reflexo solar inalterado), largura e opacidade reduzidas (`0.62×`), coluna difusa contida (`0.34f`/`0.12f`) e ondas prateadas (`#D5E4F5` a `0.72f`) sem mancha esbranquiçada larga sobre a baía.

## [1.0.0.10] - 2026-12-23

### Ilha «Está a tocar» (`DynamicMediaIsland`) — Marquee Suave & Equalizador Orgânico
- **Texto a correr (`basicMarquee`) pensado para TV:** título e subtítulo usam `basicMarquee` confortável de sofá (`32.dp/s`, pausa inicial de `1800 ms`, repetição após `2200 ms`, espaçamento `30.dp`) com *fade* horizontal inteligente nas pontas que mantém a 1.ª letra 100% nítida durante a pausa inicial e nunca ativa quando o texto cabe inteiramente na ilha.
- **Equalizador orgânico multi-harmónico (sem `RECORD_AUDIO`):** síntese com 2 frequências não-múltiplas por barra desenhada diretamente em `drawBehind` (zero recomposições por frame), sem `InfiniteTransition`, com assentamento suave em pausa (`280 ms`) e `0` frames ativos em pausa ou em modo `ultraLight` (onde o texto usa `TextOverflow.Ellipsis` estático).
- **Contraste e cores nos 3 temas (Dia/Noite):** respeita integralmente `Material`, `Glass` (corrigindo a paleta de 4 barras antes limitada a 2 cores) e `Nothing` monocromático sem verde, com `focusContentColor` quando a ilha está focada.
- **Testes unitários:** adicionados 6 testes em `DynamicMediaIslandEqualizerTest.kt` (426/426 testes a passar, `lintGithubDebug` limpo e paridade i18n mantida nos 43 locales).

## [1.0.0.9] - 2026-12-23

### Hotfix — Arco Lunar & Solar 100% Visível
- **Patamares celestes confinados à janela livre da `sky_mask.webp`:** reposicionados os 5 patamares discretos (`RISE`, `EARLY`, `ZENITH`, `LATE`, `SET`) em `CelestialPositionCalculator.kt` para garantir 100% do disco lunar e solar visível (`alpha == 255`) sobre o vale aberto entre a montanha esquerda, o telhado da cabana e a barra superior (`ARC_MIN_X = 0.36f`, `MID_STAGE_X = 0.44f`, `ARC_CENTER_X = 0.52f`, `ARC_MAX_X = 0.68f`, `DEFAULT_HORIZON_Y = 0.260f`, `DEFAULT_MOON_HORIZON_Y = 0.250f`, `DEFAULT_SUN_ARC_HEIGHT = 0.040f`, `DEFAULT_MOON_ARC_HEIGHT = 0.052f`).
- **Visibilidade nítida ao anoitecer e ao amanhecer:** elevado `MIN_EDGE_FADE` de `0.25f` (Lua) / `0.20f` (Sol) para `0.80f` em `RISE`/`SET`, garantindo contraste natural e limpo logo ao cair da noite e antes do nascer do sol, tanto em modo real como em pré-visualização.
- **Testes unitários:** atualizados e alargados os testes em `CelestialPositionCalculatorTest.kt` (420/420 testes a passar), incluindo o cenário real das 18:25 WET em Montijo e o patamar `SET` antes e no nascer do sol.

## [1.0.0.8] - 2026-12-23

### Lua & Sol Dinâmicos e 11 Wallpapers WebP Afinados
- **Lua & Sol dinâmicos:** lua procedural seletiva com fase astronómica real, `sky_mask.webp` e reflexo subtil na água apenas em *Noite + Céu limpo / Poucas nuvens* (zero lua dupla em *Nublado* e condições ocluídas); sol diurno mais visível sobre nuvens brancas (corona dourada em 2 passos `SrcOver` + `Screen`) e afastado da barra superior (`sunYVisual >= 0.220f`).
- **11 wallpapers WebP afinados (`1600×900` lossy):** correção dos reflexos cortados na água (`spring/summer/winter_day_partly_cloudy.webp`), restauro da praia em `winter_sunrise_rain.webp`, degraus superiores acesos em `summer_sunrise_storm_dry_{dark,flash}.webp`, recuperação de nuvens sem *banding* em `summer_night_storm_dry_dark.webp`, eliminação de macroblocos na água noturna (`spring_night_clear.webp`, `winter_night_partly_cloudy.webp`, `autumn_night_snow.webp`) e flocos em `spring_night_snow.webp`.

### Regras Unificadas, Contraste WCAG AA & 3 Temas
- **Meteorologia, lua e Dia/Noite unificados:** fonte única de verdade para `wmoCode + cloudCoverPercent` (incluindo `WMO 1` e `WMO 2` → *Poucas nuvens* nos 43 locales e `cloud_cover` horário opcional), fallback Dia/Noite alinhado entre o Launcher e o `PureGDreamService` (mantendo `SUNRISE`/`SUNSET` em polaridade escura), isolamento de `previewOverride` e consolidação de `MoonPhaseCalculator`.
- **Contraste WCAG AA, 3 temas, `PureGDreamService` & layout:** placas translúcidas diurnas em Material/Glass/Nothing (modo Noite intocado, painéis Glass Noite reforçados, `textMuted` WCAG AA nos 3 temas), remoção de `secondary = scheme.success` em `Theme.kt`, Nothing monocromático sem `Tiny5` em texto pt-PT nem glifos ausentes, `PureGDreamService` alinhado aos 3 temas, `DynamicMediaIsland` e `NothingScreensaver` sem sobreposições, overscan TV (`26–27.dp`), `verticalFadingEdges`/`horizontalFadingEdges` e modais seguros em 720p.

### Navegação D-Pad, `BACK` & QA `.debug`
- **Foco D-Pad, `BACK` e builds `.debug`:** `RemoteRemapDialog` com `BackHandler` sempre ativo, restauro de foco pós-frame unificado (`requestFocusAfterDismiss`) em todos os diálogos, eliminação de duplo foco em Glass/Nothing, 1.º `BACK` reversível na confirmação de desinstalação e exclusão de `io.pureg.launcher.*` em `HomeButtonServiceParser.kt` para permitir builds `.debug` lado a lado.

## [1.0.0.7] - 2026-12-22

### Pack Dinâmico Revisto (78 WebP) & Wallpaper
- **Pack dinâmico revisto (78 WebP):** 40 noites reiluminadas + 57 correções de escadas, cascata, nevoeiro, lua, chuva, nuvens e horizonte de inverno (`1600×900`, `q=86`).
- **Wallpaper Dinâmico (P2):** *Fundo & Ecrã* deixa de exibir «Pré-visualização ativa · 19:15» com a pré-visualização desligada e suaviza a transmissão solar em `CLOUDY` antes do pôr do sol.

### Navegação, Notificações & Temas (P0–P2)
- **Acesso a Notificações Multimédia (P0):** atalho/aviso contextual em *Fundo & Ecrã* e no *Onboarding* quando desativado, e correção da string pt-PT.
- **Navegação & Diálogos (P1):** `RemoteRemapDialog` fecha no 1.º `BACK` com restauro de foco reforçado nas Definições.
- **Temas Material, Glass e Nothing (P1–P2):** diacríticos pt-PT limpos no *Nothing*, scrim/contraste no `NothingScreensaver`, dock *Glass* com os 5 cartões sem corte, ícone meteorológico noturno corrigido, *fading edges* verticais (Apps, Definições) e `FlowRow` em *Fundo Estático Base*.

### Polimentos P3
- **Weather Sheet:** sem travessão `—` nos cartões sem chuva e com fade vertical topo+base.
- **Badges sazonais:** gorro de Natal reposicionado e mais compacto em `Início`.
- **Glass & Nothing:** sidebar *Glass* (`232.dp`) sem quebra de linha nas categorias, contraste do pill `1× / 2× / Longo` no `RemoteRemapDialog` e ícones do `SettingsToggleCard` alinhados ao `focusDot` no tema *Nothing*.

## [1.0.0.6] - 2026-12-22

### Correções de Navegação & Estabilidade (Auditoria Real em Release)
- **Recuperação de Acessibilidade (Grace Period 4 s):** eliminados falsos pop-ups de «Serviço em pausa após atualização» perante desconexões transitórias do serviço no Android TV 14.
- **Navegação `BACK` e Foco nos Diálogos:** sincronizado o foco ao fechar `RemoteRemapDialog` e restantes modais das Definições, eliminando a perda de foco visual e o duplo `BACK` na coluna esquerda e na barra lateral.
- **Botão de Remapeamento (43 idiomas):** removido o sinal `+` duplicado em «Adicionar botão».

### Polimento Visual & Wallpaper Dinâmico
- **Renderização Fiel dos Wallpapers Noturnos:** removido o escurecimento artificial por `ColorMatrix`/scrim para preservar o contraste e a exposição originais dos ficheiros WebP.
- **Listas com Scroll e Tipografia:** adicionado *fading edge* subtil no topo de «Continuar a Ver» (3 temas) e da previsão meteorológica (desativado em modo ultra-leve), descrições dos temas em 3 linhas sem cortes, folga vertical para diacríticos na fonte `NothingDot` e 7.º dia a largura total na previsão.

## [1.0.0.5] - 2026-12-22

### Wallpaper Dinâmico, Meteorologia & Polimento Visual
- **Lua Original e Reflexo Natural na Água:** removido o overlay lunar sintético (`moon_0..7.webp` e reflexo noturno artificial), eliminando duplicações sobre nuvens e calibrando o escurecimento noturno para manter a noite escura sem abafar a lua original nem o seu reflexo na baía (redução de ~141 KB no APK).
- **Ícone Meteorológico Real (Dia/Noite):** substituído o ícone fixo de sol por `WeatherConditionIcon` dinâmico com suporte a todas as condições e distinção Dia/Noite nos 3 temas do Ecrã Inicial, nos ecrãs de bloqueio (Material e Glass) e no painel de previsão.
- **Encaixe dos 15 Detalhes Sazonais:** corrigido o recorte (*clipping*) e o posicionamento do Chapéu de Natal e dos restantes 14 ícones sazonais sobre o separador «Início» na barra superior (Material, Glass e Nothing, LTR/RTL).

## [1.0.0.4] - 2026-12-21

### Novidades & Polimento Visual
- **15 Detalhes Sazonais no Menu (100% Offline):** novos ícones vetoriais discretos sobre o separador «Início» nos 3 temas (Material, Glass e Nothing — Dia/Noite), com hemisfério automático para as 4 estações, Páscoa/Carnaval calculados offline, Ano Novo Lunar por idioma e interruptor dedicado em **Definições → Aparência**.
- **Noite Realmente Escura + Informação da Lua:** escurecimento noturno realista no bake do wallpaper (modulado por nuvens e fase lunar, preservando as luzes quentes da cabana, escadas e fogueira sem custo em 2 GB RAM) e exibição da fase/iluminação lunar junto à temperatura e no painel de previsão.
- **Fundo de Marca no Assistente Inicial:** o Onboarding passa a usar um fundo dedicado da PureG Launcher reativo a Dia/Noite em vez de expor o ecrã inicial vazio por trás.

### Correções de Navegação D-Pad
- **Remapeamento de Botões:** corrigido o regresso à coluna esquerda por D-Pad Esquerda (com suporte RTL e fallback garantido) e navegação `BACK` por 4 camadas sem precisar de fechar e reabrir o menu para mapear outro botão.
- **Troca de Tema nas Definições:** corrigida a perda de foco que fazia saltar para o separador «Início» ao premir qualquer tecla depois de mudar entre Material, Glass e Nothing.

## [1.0.0.3] - 2026-12-21

### Atualizador & Estabilidade
- **Novo Ecrã de Atualização (Material, Glass e Nothing):** cabeçalho comparativo de versões (`vAtual → vNova`) com tamanho do APK, data da release, notas legíveis com scroll D-Pad, selo SHA-256 e progresso em 4 etapas (Verificar → Transferir → Validar → Instalar) com cancelamento real.
- **Reabertura Automática Pós-Atualização:** após concluir uma auto-atualização, a PureG Launcher volta automaticamente para primeiro plano (`MY_PACKAGE_REPLACED` + reforço via Acessibilidade em Android 14–16), evitando ficar preso no launcher de stock.
- **Segurança do Atualizador & Clean Debloat:** validação SHA-256 *fail-closed*, verificação de assinatura também em Android 8.0/8.1 (API 26–27), limpeza de sessões `PackageInstaller` pendentes e APKs falhados, correção de corrida BAL (`AtomicInteger`) e chamadas CleanYourTV movidas para `Dispatchers.IO` com timeout seguro.

### D-Pad, Performance (2 GB RAM), Contraste & i18n
- **Foco D-Pad & Fluxos:** corrigido restauro de foco após recomposição no Remapeamento, Onboarding (4 passos) e Autocomplete de Cidade, bloqueio de foco de fundo durante aprendizagem de teclas e eliminação do fallback silencioso para Lisboa.
- **Eficiência em Boxes ≤ 2 GB RAM:** corrigida retenção de `uiState` em segundo plano (`WhileSubscribed`), cache de capa de média em `NowPlayingRepository`, eliminação de I/O na Main Thread e respeito total por `ultraLightActive` / `RGB_565`.
- **Contraste Dia/Noite & 43 Locales:** contraste reforçado em Glass Dia e Nothing Dia, tradução completa das novas chaves nos 43 idiomas, alinhamento `id-rID`/`he-rIL` e remoção de recursos não utilizados.

## [1.0.0.2] - 2026-12-21

### Melhorias & Novidades
- **Remapeamento de Botões (Motor & UI):** motor reescrito com simetria rigorosa `ACTION_DOWN`/`ACTION_UP`, proteção contra repetições, correção de colisões em teclas `KEYCODE_UNKNOWN`, disparo imediato no `ACTION_UP` sem espera quando não há duplo toque e modo de aprendizagem seguro. Novo menu Android TV de **2 colunas (Mestre-Detalhe)** com seletor em 2 separadores, gravação imediata e adaptação total aos temas Material, Glass e Nothing (Dia e Noite).
- **Meteorologia 100% Manual com Autocomplete:** removida por completo a deteção automática de localização (zero permissões de localização e zero chamadas de geolocalização por IP). Pesquisa de cidade com sugestões automáticas em tempo real via Open-Meteo e navegação D-Pad direta.
- **Assistente Inicial (4 Passos) & Ecrã Inicial:** adicionado atalho opcional para remapeamento de teclas no Passo 2, novo Passo 3 de escolha de cidade com sugestões automáticas e indicação clicável **«Definir cidade»** no Ecrã Inicial quando nenhuma cidade está configurada.

## [v1.0.0.1] - 2026-12-20
### Lançamento Inicial Limpo (`versionCode = 1`)

> **Nota de instalação limpa:** esta versão inaugura a série `1.x` com `versionCode = 1`. Quem tiver instalada uma versão anterior da série `0.x` deve desinstalá-la primeiro antes de instalar a `v1.0.0.1`.

- **3 Temas Visuais (Automático / Dia / Noite):** **PureG Material** (barra superior à esquerda estilo Google TV), **PureG Glass** (painéis translúcidos estilo tvOS) e **PureG Nothing** (densidade *dot-matrix*, relógio 5×7 e módulos bento no Início).
- **Wallpaper Dinâmico em Tempo Real:** paisagens Full HD com 4 estações, 4 períodos solares, meteorologia Open-Meteo (com deteção automática por IP), Sol e Lua em 5 patamares fixos com reflexos, relâmpagos em tempestades, camada festiva de Natal opcional (`Auto` / `Ligado` / `Desligado`) e 8 fundos estáticos base.
- **Início & Previsão do Tempo:** relógio e meteorologia clicáveis com previsão horária (24h) e diária (7 dias), Ilha Dinâmica Multimédia, indicadores de Rede e VPN, atalho para Google Play Store, Mensagem Pessoal opcional via `.txt` HTTPS / GitHub Gist (`AVISO:`, `SURPRESA:`, `DATA DD-MM:`) e prateleira de Favoritas com 5 formas e 3 tamanhos de ícones.
- **Continuar a Ver:** prateleiras horizontais dedicadas por serviço/stream nos 3 temas, suporte para **Simkl** (login por QR/PIN + seletor de app destino) e enriquecimento opcional via **TMDB**, formatos `16:9` e `2:3` e gestão individual de serviços.
- **Aplicações:** pastas de aplicações, gestão de aplicações ocultas, Modo Mover com foco contínuo e menu de contexto por pressão longa em `OK` (incluindo detalhes da app e desinstalação).
- **Botão Home, Remapeamento & Protetor de Ecrã:** serviço de Acessibilidade (`canRetrieveWindowContent="false"`) para Android TV, Google TV, Sony, TCL, Xiaomi e Fire TV; remapeamento de teclas (toque simples, duplo e longo); e `DreamService` configurável nos 3 temas.
- **Desempenho `<= 2 GB RAM`, Ponte Clean Debloat, Doações & Atualizador:** perfis de memória (`Automático` / `Equilibrado` / `Ultra-Leve`), botão *Limpar cache e reiniciar*, integração AIDL com PureG Clean Debloat, códigos QR de Doações (€ / $), 43 idiomas e atualizador integrado via GitHub com verificação de integridade e ponte local de token por PIN.
