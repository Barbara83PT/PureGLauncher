package io.pureg.launcher.feature.updater

/**
 * Throttle puro (testável) da verificação automática de atualizações no arranque:
 * no máximo uma verificação por janela de tempo persistida entre sessões. As ações
 * manuais do utilizador («Procurar atualizações») nunca passam por aqui.
 */
object UpdateCheckThrottle {

    /** Janela por omissão: 24h (dentro da faixa 12h–24h definida no guia). */
    const val AUTO_CHECK_INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1000L

    /**
     * Devolve `true` quando a verificação automática pode correr agora:
     * - nunca verificou (`lastCheckMillis <= 0`);
     * - intervalo inválido (`intervalMillis <= 0`);
     * - decorrido [intervalMillis] desde a última verificação concluída.
     * Um timestamp no futuro (relógio atrasado/corrigido) NÃO repõe a verificação.
     */
    fun shouldRunCheck(lastCheckMillis: Long, nowMillis: Long, intervalMillis: Long): Boolean {
        if (intervalMillis <= 0L) return true
        if (lastCheckMillis <= 0L) return true
        if (nowMillis < lastCheckMillis) return false
        return nowMillis - lastCheckMillis >= intervalMillis
    }
}
