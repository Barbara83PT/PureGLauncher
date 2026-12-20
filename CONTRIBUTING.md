# Contribuir para a PureG Launcher

Obrigado pelo interesse em melhorar a **PureG Launcher**!

## Requisitos de Desenvolvimento

- **JDK 21**
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)
- **Python 3** (para validação de traduções em `tools/i18n_sync.py`)

## Boas Práticas Antes de Abrir um Pull Request

1. **Foco e navegação em TV (D-Pad):** todas as alterações de interface devem funcionar 100% com comando de TV (setas, OK, Voltar e Home), sem becos sem saída de foco.
2. **Os 3 temas em Dia e Noite:** verifica o contraste e o alinhamento em **PureG Material**, **PureG Glass** e **PureG Nothing** (tanto em Modo Dia como em Modo Noite).
3. **Boxes com `<= 2 GB RAM`:** evita alocações desnecessárias em `DrawScope`, bitmaps não libertados e efeitos pesados sem guarda `ultraLightActive`.
4. **Internacionalização (43 locales):** adiciona novas strings em `app/src/main/res/values/strings.xml` e `app/src/main/res/values-pt-rPT/strings.xml`, e sincroniza com:
   ```bash
   python3 tools/i18n_sync.py --scaffold-all
   python3 tools/i18n_sync.py --check
   ```
5. **Testes e Lint:** executa antes de submeter:
   ```bash
   ./gradlew :app:testGithubDebugUnitTest :app:lintGithubDebug
   ```
6. **Privacidade:** nunca incluas dados pessoais reais, IPs locais da tua rede, tokens, keystores ou ficheiros `.env` nos commits ou capturas de ecrã.
