package io.pureg.launcher.core.coroutines

import kotlinx.coroutines.CancellationException

/**
 * Alternativa segura a `runCatching` para código `suspend` e corrotinas:
 * captura falhas operacionais em [Result.failure], mas relança SEMPRE [CancellationException]
 * para preservar a concorrência estruturada do Kotlin Coroutines.
 */
inline fun <R> runSuspendCatching(block: () -> R): Result<R> {
    return try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }
}
