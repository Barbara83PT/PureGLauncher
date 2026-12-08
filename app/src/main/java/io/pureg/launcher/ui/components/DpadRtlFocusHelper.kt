package io.pureg.launcher.ui.components

import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.LayoutDirection

/**
 * Resultado físico (esquerda/direita) resolvido a partir de alvos lógicos (`start`/`end`)
 * consoante a direção do layout (LTR vs RTL).
 */
data class ResolvedHorizontalFocusTargets<T>(
    val left: T?,
    val right: T?,
)

/**
 * Mapeamento puro (testável em JVM) entre direções lógicas (`start`/`end`) e direções físicas
 * do comando D-Pad (`left`/`right`) para suportar idiomas RTL (`ar`, `iw-rIL`, `fa-rIR`)
 * sem quebrar nenhum contrato D-Pad em LTR.
 */
object DpadRtlFocusResolver {

    fun <T> resolveHorizontal(
        isRtl: Boolean,
        start: T? = null,
        end: T? = null,
    ): ResolvedHorizontalFocusTargets<T> {
        return if (isRtl) {
            ResolvedHorizontalFocusTargets(left = end, right = start)
        } else {
            ResolvedHorizontalFocusTargets(left = start, right = end)
        }
    }
}

/**
 * Aplica alvos horizontais lógicos (`start`/`end`) em [FocusProperties] respeitando [layoutDirection].
 * Em LTR: `start -> left`, `end -> right`.
 * Em RTL: `start -> right`, `end -> left`.
 */
fun FocusProperties.applyHorizontalFocus(
    layoutDirection: LayoutDirection,
    start: FocusRequester? = null,
    end: FocusRequester? = null,
) {
    val resolved = DpadRtlFocusResolver.resolveHorizontal(
        isRtl = layoutDirection == LayoutDirection.Rtl,
        start = start,
        end = end,
    )
    if (resolved.left != null) {
        left = resolved.left
    }
    if (resolved.right != null) {
        right = resolved.right
    }
}
