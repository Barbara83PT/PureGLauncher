package io.pureg.launcher.ui.about

/**
 * Configuração centralizada do ecrã **Acerca / Créditos e Apoiar**.
 *
 * Edita este ficheiro para preencher os créditos definitivos da ROM,
 * autor, colaboradores e o link/QR real de apoio ("Pagar um café").
 */
object CreditsConfig {

    /**
     * Controla a visibilidade do cartão de apoio com Código QR.
     * Define como `false` se quiseres ocultar o cartão numa variante específica.
     */
    const val SHOW_DONATION_QR: Boolean = true

    /**
     * Marca o QR atual como exemplo.
     * Altera para `false` depois de configurares o teu URL real ou imagem QR definitiva.
     */
    const val IS_PLACEHOLDER_QR: Boolean = false

    /**
     * URL de apoio opcional (mantido vazio quando os QR codes EUR/USD embutidos estão ativos).
     */
    const val DONATION_URL: String = ""

    /**
     * URL HTTPS público da Política de Privacidade oficial da PureG Launcher.
     */
    const val PRIVACY_POLICY_URL: String =
        "https://github.com/Barbara83PT/PureGLauncher/blob/main/PRIVACY_POLICY.md"

    data class CreditEntry(
        val role: String,
        val value: String,
    )

    /**
     * Lista de créditos apresentada no cartão da coluna esquerda.
     * Mantém entre 3 e 4 entradas curtas para evitar scroll em ecrãs 16:9 (1920×1080).
     */
    val entries: List<CreditEntry> = listOf(
        CreditEntry(
            role = "Desenvolvimento e Marca",
            value = "PureG Dev",
        ),
        CreditEntry(
            role = "Plataforma",
            value = "Android TV / Google TV",
        ),
        CreditEntry(
            role = "Ecossistema",
            value = "PureG Launcher · PureG Clean Debloat · PureG Fix5555",
        ),
    )
}
