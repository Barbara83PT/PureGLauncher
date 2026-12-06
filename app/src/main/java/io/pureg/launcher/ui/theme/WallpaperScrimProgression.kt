package io.pureg.launcher.ui.theme

/**
 * Escurecimento progressivo do wallpaper por ecrã (sem blur extra, para <= 2 GB RAM).
 *
 * A progressão é intencional e crescente:
 * 1. Ecrã de Bloqueio / DreamService: wallpaper na luminosidade original — 0 % de scrim.
 * 2. Separador "Início": escurece ligeiramente para o relógio e a dock ganharem contraste.
 * 3. Separador "Continuar a Ver": escurece mais para destacar cartões, títulos e Hero.
 *
 * Função pura (testável na JVM): o MainActivity anima o valor devolvido com
 * `animateFloatAsState`, produzindo a transição suave entre ecrãs.
 */
object WallpaperScrimProgression {

    /** DreamService / protetor de ecrã: wallpaper puro. */
    const val DREAM_SERVICE = 0f

    /** Separador "Início": mantém exatamente o mesmo brilho do Ecrã de Bloqueio (0 % de escurecimento). */
    const val HOME = 0f

    /** Separador "Continuar a Ver": mantém o brilho natural do wallpaper (o Hero gere o seu próprio scrim). */
    const val WATCH_NEXT = 0f

    /** Restantes navegações (Aplicações, Widgets, Definições): brilho consistente sem escurecer a imagem. */
    const val SECONDARY_SCREENS = 0f

    /**
     * Scrim para um estado de ecrã.
     *
     * @param isDreamService protetor de ecrã ativo (inclui pré-visualização em ecrã inteiro).
     * @param destination navegação ativa; `null` quando não há shell visível.
     */
    fun resolve(
        isDreamService: Boolean,
        destination: LauncherDestinationLike?,
    ): Float = when {
        isDreamService -> DREAM_SERVICE
        destination == LauncherDestinationLike.HOME -> HOME
        destination == LauncherDestinationLike.WATCH_NEXT -> WATCH_NEXT
        destination == null -> DREAM_SERVICE
        else -> SECONDARY_SCREENS
    }

    /**
     * Enumeração mínima para não acoplar este módulo puro ao pacote de navegação nos testes.
     * O chamador mapeia a sua `LauncherDestination` para este tipo.
     */
    enum class LauncherDestinationLike {
        HOME,
        WATCH_NEXT,
        APPS,
        WIDGETS,
        SETTINGS,
    }

    /** Garante a progressão DreamService <= Início <= Continuar a Ver. */
    fun isMonotonicProgression(): Boolean =
        DREAM_SERVICE <= HOME && HOME <= WATCH_NEXT && WATCH_NEXT <= SECONDARY_SCREENS
}
