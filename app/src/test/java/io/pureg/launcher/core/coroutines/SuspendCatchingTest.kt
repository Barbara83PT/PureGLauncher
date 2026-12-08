package io.pureg.launcher.core.coroutines

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Testes unitários de [runSuspendCatching] ([ALTO-04]):
 * garante relançamento obrigatório de [CancellationException] e captura de erros operacionais.
 */
class SuspendCatchingTest {

    @Test
    fun `relanca CancellationException diretamente sem a engolir em Result failure`() {
        var caughtCancellation = false
        try {
            runSuspendCatching {
                throw CancellationException("cancelado")
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue("CancellationException tem de ser relançada", caughtCancellation)
    }

    @Test
    fun `cancelamento de corrotina filha propaga-se corretamente e nao continua execucao`() = runTest {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        var continuedAfterCancel = false

        val job = launch {
            runSuspendCatching {
                started.complete(Unit)
                gate.await()
            }
            continuedAfterCancel = true
        }

        started.await()
        job.cancel()
        job.join()

        assertTrue(job.isCancelled)
        assertTrue(
            "Bloco após runSuspendCatching não pode executar após cancelamento",
            !continuedAfterCancel,
        )
    }

    @Test
    fun `captura excecoes operacionais em Result failure e devolve sucesso normalmente`() {
        val failure = runSuspendCatching<String> { throw IOException("sem rede") }
        assertTrue(failure.isFailure)
        assertTrue(failure.exceptionOrNull() is IOException)

        val success = runSuspendCatching { 42 }
        assertTrue(success.isSuccess)
        assertEquals(42, success.getOrNull())
    }
}
