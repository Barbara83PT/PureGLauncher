# Guia de Utilização e Definições — PureG Launcher (`v1.0.0.1`)

Este guia descreve todas as secções reais da **PureG Launcher `v1.0.0.1`**, a sintaxe da Mensagem Pessoal, o remapeamento do comando e as integrações opcionais.

---

## 1. Navegação Principal e Atalhos

- **Barra Superior:** 3 separadores principais — **Início**, **Continuar a Ver** e **Aplicações** — mais o bloco utilitário à direita (**Ilha Dinâmica Multimédia**, indicador de **Rede**, botão **VPN**, **Google Play Store** e **Definições**).
- **Botão `OK` longo (ou tecla Menu) numa aplicação:** abre o menu de contexto (*Abrir*, *Favorito*, *Mover*, *Mover para pasta*, *Ocultar/Mostrar*, *Info da app* e *Desinstalar*).
- **Botão `Voltar` (`BACK`) no Início:** fecha qualquer diálogo/overlay aberto; se estiveres no Início sem overlays, ativa o **Protetor de Ecrã**.
- **Relógio / Meteorologia no Início:** prime `OK` para abrir a **Previsão do Tempo** em ecrã inteiro (24 horas + 7 dias) ou, se ainda não tiveres cidade definida («Definir cidade»), o seletor manual de cidade com sugestões automáticas (sem permissões de localização nem geolocalização por IP).

---

## 2. Mapa das Definições (5 Categorias + Definições do Sistema)

### 2.1 Aparência & Início
- **Tema dos Menus:** `PureG Material`, `PureG Glass` ou `PureG Nothing`.
- **Modo de Iluminação:** `Automático`, `Dia` ou `Noite`.
- **Opções exclusivas do tema Nothing:** *Densidade da Matriz de Pontos* (`Fina`, `Equilibrada`, `Compacta`) e *Relógio Dot-Matrix 5×7 no Início*.
- **Ícones & Mosaicos:** *Forma* (`16:9`, `Quadrado`, `Redondo`, `Squircle`, `Retângulo Suave`), *Tamanho* (`Pequeno`, `Médio`, `Grande`), *Mostrar nomes no Início* e *Realce por cor dominante do ícone*.
- **Ecrã Inicial & Barra Superior:** *Ilha Dinâmica de Multimédia*, *Mensagem Diária no Início* (com campo para o link `.txt` HTTPS) e *Botão VPN na barra superior*.

### 2.2 Fundo & Ecrã
- **Wallpaper Dinâmico:** ativa/desativa as paisagens dinâmicas em tempo real (5 patamares solares/lunares, estações e meteorologia).
- **Ambiente Natalício:** `Auto (1 dez – Dia de Reis)`, `Ligado` ou `Desligado` (árvore de Natal e luzes coloridas na cabana sobre a paisagem real).
- **Fundo Estático Base:** 8 estilos (`Padrão do Tema`, `PureG Brand`, `Gradiente Slate`, `Preto / Branco Puro`, `Grelha Dot-Matrix`, `Grafite Técnica`, `Lago Alpino (Glass)`, `Atmosférico (Glass)`).
- **Cidade e Localização** e **Sincronização Meteorológica**.
- **Proteção de Ecrã (`PureG Dream`):** *Definir como Predefinido*, *Pré-visualizar* e toggles individuais (*Horas*, *Dia da Semana e Data*, *Meteorologia*, *A Tocar Agora*).

### 2.3 Continuar a Ver
- **Visual:** *Capas de cinema (Hero)*, *Backdrop edge-to-edge* e *Formato dos Cartões* (`Paisagem compacto 16:9` ou `Póster 2:3`).
- **Conta Simkl:** *Ligar/Desligar conta Simkl (QR/PIN)*, *Sincronizar Simkl agora* e *Abrir títulos do Simkl em* (`Automático`, `Stremio`, `Jellyfin`, `Kodi`, `Pesquisa Android TV`).
- **Serviços de Streaming:** *Acesso a Continuar a Ver* (permissão), *Incluir canais de sugestões* e toggles individuais por serviço.
- **Avançado (TMDB):** *Token de Leitura TMDB* pessoal e toggle *Enriquecimento TMDB*.

### 2.4 Geral & Sistema
- **Idioma:** seleção entre os **43 idiomas** oficiais Android TV.
- **Botão Home predefinido:** configuração do serviço de Acessibilidade (`canRetrieveWindowContent="false"`), aviso de definições restritas (Android 13/14+) e integração com a ponte Clean Debloat.
- **Remapear teclas do comando:** configurar **toque simples**, **duplo toque** e **toque longo** por tecla física (com modo de aprendizagem). Ações disponíveis: *Padrão*, *Desativar botão*, *Abrir Início/Aplicações/Definições/Protetor de Ecrã* ou *Abrir qualquer aplicação*.
- **Acesso a A Tocar Agora (Notificações):** ativa a leitura de sessões multimédia para a Ilha Dinâmica e o Protetor de Ecrã.
- **Movimento & Launcher Stock:** *Escala marcada no foco D-Pad* e *Voltar à Launcher Stock*.

### 2.5 Avançado & Sobre
- **Perfil de Memória (RAM):** `Automático` (deteta automaticamente boxes `<= 2 GB RAM`), `Equilibrado` ou `Ultra-Leve`.
- **Ferramentas:** *Ligação PureG Clean Bridge*, *Atualizações (GitHub)* (inclui ponte HTTP local com PIN de 6 dígitos para introduzir um GitHub PAT pelo telemóvel), *Verificar atualizações no arranque* (throttle 24h + ETag) e *Limpar cache e reiniciar*.
- **Sobre & Apoio:** versão atual, **Apoiar o projeto (Doações QR € / $)** e **Política de Privacidade**.

### 2.6 Definições do Sistema
- Atalho direto no fundo da barra lateral para abrir as Definições nativas do Android TV / Google TV.

---

## 3. Sintaxe do Feed `.txt` da Mensagem Pessoal

Em **Definições → Aparência & Início**, ativa **Mensagem Diária no Início** e introduz um link **HTTPS** para um ficheiro `.txt` (URLs de **GitHub Gist** são convertidos automaticamente para o link *raw*):

```text
# Comentários começam por #
AVISO: Reunião de família às 20h!
SURPRESA: Hoje há noite de cinema na sala.
DATA 25-12: Feliz Natal! | Boas Festas
Bom dia! Aproveita o teu dia.
```

- `AVISO:` — mensagem destacada com prioridade máxima.
- `SURPRESA:` — cartão surpresa (1.º clique revela inline; 2.º clique abre o leitor).
- `DATA DD-MM:` ou `DATA DD/MM:` — só aparece na data indicada.
- `|` — separa a mensagem de um título personalizado opcional.

---

## 4. Integração com Simkl, TMDB e PureG Clean Debloat

- **Simkl:** em *Definições → Continuar a Ver → Ligar conta Simkl*, lê o código QR com o telemóvel (ou introduz o PIN). Depois de ligado, escolhe a app destino (ex.: Stremio, Jellyfin, Kodi) para abrir os títulos diretamente.
- **TMDB (opcional):** expande *Avançado* em *Continuar a Ver*, cola o teu *Read Access Token* pessoal do TMDB e ativa o enriquecimento de capas. O token é guardado cifrado localmente com Android Keystore (`AES/GCM/NoPadding`).
- **PureG Clean Debloat (opcional):** se tiveres a app companion instalada com assinatura compatível, a ponte AIDL permite conceder `READ_TV_LISTINGS` via ADB local, ativar fallback de *Watch Next* e gerir/repor a launcher de origem.
