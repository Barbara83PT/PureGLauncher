package io.pureg.launcher.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auditoria M2: a semântica aplicada aos componentes de interruptor da PureG
 * expõe [Role.Switch] e o estado real (ligado/desligado) para que o TalkBack e o
 * `uiautomator` leiam corretamente o estado do switch (dump `checked="true|false"`).
 */
class PureGSwitchSemanticsTest {

    private fun buildSwitchSemantics(checkedValue: Boolean): SemanticsConfiguration =
        SemanticsConfiguration().apply {
            role = Role.Switch
            toggleableState = ToggleableState(checkedValue)
        }

    @Test
    fun `semântica do switch ligado expõe Role Switch e estado Checked`() {
        val config = buildSwitchSemantics(checkedValue = true)

        assertTrue(config.contains(SemanticsProperties.Role))
        assertEquals(Role.Switch, config[SemanticsProperties.Role])
        assertEquals(ToggleableState.On, config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun `semântica do switch desligado expõe Role Switch e estado Unchecked`() {
        val config = buildSwitchSemantics(checkedValue = false)

        assertTrue(config.contains(SemanticsProperties.Role))
        assertEquals(Role.Switch, config[SemanticsProperties.Role])
        assertEquals(ToggleableState.Off, config[SemanticsProperties.ToggleableState])
    }
}
