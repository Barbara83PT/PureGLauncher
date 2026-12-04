package io.pureg.launcher.feature.homebutton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Os três estados reais do serviço de acessibilidade.
 *
 * O estado `LISTED_ZOMBIE` é o que o diagnóstico na Google TV Streamer revelou após
 * `PACKAGE_REPLACED`: o serviço continua em `ENABLED_ACCESSIBILITY_SERVICES` mas sem
 * instância em memória, e o Android não o religa sozinho.
 */
class AccessibilityServiceStateTest {

    @Test
    fun `servico desligado quando nao esta listado`() {
        assertEquals(
            AccessibilityServiceState.DISABLED,
            resolveAccessibilityServiceState(
                listedInSettings = false,
                masterEnabled = true,
                runtimeConnected = false,
            ),
        )
    }

    @Test
    fun `master switch desligado conta como desligado`() {
        assertEquals(
            AccessibilityServiceState.DISABLED,
            resolveAccessibilityServiceState(
                listedInSettings = true,
                masterEnabled = false,
                runtimeConnected = false,
            ),
        )
    }

    @Test
    fun `listado sem instancia e zombie (tipico depois de atualizar o APK)`() {
        assertEquals(
            AccessibilityServiceState.LISTED_ZOMBIE,
            resolveAccessibilityServiceState(
                listedInSettings = true,
                masterEnabled = true,
                runtimeConnected = false,
            ),
        )
    }

    @Test
    fun `instancia em memoria significa operacional`() {
        assertEquals(
            AccessibilityServiceState.RUNNING,
            resolveAccessibilityServiceState(
                listedInSettings = true,
                masterEnabled = true,
                runtimeConnected = true,
            ),
        )
        // Mesmo que o Settings ainda não tenha propagado o estado, a instância manda.
        assertEquals(
            AccessibilityServiceState.RUNNING,
            resolveAccessibilityServiceState(
                listedInSettings = false,
                masterEnabled = false,
                runtimeConnected = true,
            ),
        )
    }

    @Test
    fun `modo debloat nativo dispensa acessibilidade`() {
        assertEquals(
            AccessibilityServiceState.RUNNING,
            resolveAccessibilityServiceState(
                listedInSettings = false,
                masterEnabled = false,
                runtimeConnected = false,
                resolvedHomeIsPureG = true,
            ),
        )
    }

    @Test
    fun `config so fica efetivamente ativa quando o servico corre`() {
        val zombie = HomeButtonConfig(
            isServiceEnabledInSystem = true,
            isInterceptEnabled = true,
            accessibilityState = AccessibilityServiceState.LISTED_ZOMBIE,
        )
        assertTrue("zombie tem de ser detetável pela UI", zombie.isZombie)
        assertFalse("zombie não pode contar como ativo", zombie.isEffectivelyActive)

        val running = HomeButtonConfig(
            isServiceEnabledInSystem = true,
            isInterceptEnabled = true,
            accessibilityState = AccessibilityServiceState.RUNNING,
        )
        assertTrue(running.isEffectivelyActive)
        assertFalse(running.isZombie)

        val disabled = HomeButtonConfig(
            isServiceEnabledInSystem = false,
            isInterceptEnabled = true,
            accessibilityState = AccessibilityServiceState.DISABLED,
        )
        assertFalse(disabled.isEffectivelyActive)
        assertFalse(disabled.isZombie)

        // Debloat nativo: Home resolvido para a PureG sem serviço de acessibilidade.
        val native = HomeButtonConfig(
            isServiceEnabledInSystem = false,
            isInterceptEnabled = true,
            isResolvedAsDefaultHome = true,
            accessibilityState = AccessibilityServiceState.DISABLED,
        )
        assertTrue(native.isEffectivelyActive)
    }
}
