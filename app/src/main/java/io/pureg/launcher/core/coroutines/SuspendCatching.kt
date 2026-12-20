package io.pureg.launcher.core.coroutines

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler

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

/**
 * Handler centralizado para scopes de aplicação/repositório, evitando falhas silenciosas
 * ou terminação inesperada de corrotinas de fundo. Seguro tanto em Android como em JVM tests.
 */
object PureGCoroutineHandlers {
    fun defaultHandler(tag: String): CoroutineExceptionHandler =
        CoroutineExceptionHandler { _, throwable ->
            if (throwable is CancellationException) return@CoroutineExceptionHandler
            runCatching {
                Log.w("PureGCoroutine[$tag]", "Exceção não tratada em corrotina de fundo", throwable)
            }
        }
}
