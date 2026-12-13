package io.pureg.launcher.audit

import io.pureg.launcher.core.security.SecureTokenCipher
import io.pureg.launcher.core.security.TokenKeyProvider
import io.pureg.launcher.feature.profiles.LauncherProfile
import io.pureg.launcher.feature.profiles.ProfileKind
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
// ignore
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Regressões do Lote 1 (auditoria v0.0.37):
 * - UNLOCK obrigatório ao voltar para Admin / entrar em Definições (gate puro);
 * - ausência de `.take(30)` na lista de apps de perfis (inspeção de fonte);
 * - fail-closed em [SecureTokenCipher] (zero plaintext quando o Keystore falha);
 * - título do passo do Onboarding em `scheme.onSurface` (nunca branco sobre folha);
 * - `TmdbTokenDialog` no host visual comum (glass + scheme + restauro de foco).
 */
class Lote1P0RegressionTest {

    private val admin = LauncherProfile(id = "admin", name = "Admin", kind = ProfileKind.ADMIN)
    private val child = LauncherProfile(id = "kid", name = "Criança", kind = ProfileKind.CHILD)
    private val guest = LauncherProfile(id = "guest", name = "Convidado", kind = ProfileKind.GUEST)

    // ------------------------------------------------------------------ gate PIN
    @Test
    fun `voltar para Admin a partir de restrito com PIN exige UNLOCK`() {
        assertTrue(
            ProfilePinPolicy.requiresPinUnlock(
                activeProfile = child,
                hasPin = true,
                targetIsRestricted = false,
                enteringSettings = false,
            ),
        )
        assertTrue(
            ProfilePinPolicy.requiresPinUnlock(
                activeProfile = guest,
                hasPin = true,
                targetIsRestricted = false,
                enteringSettings = false,
            ),
        )
    }

    @Test
    fun `entrar em Definicoes a partir de restrito com PIN exige UNLOCK`() {
        assertTrue(
            ProfilePinPolicy.requiresPinUnlock(
                activeProfile = child,
                hasPin = true,
                targetIsRestricted = true,
                enteringSettings = true,
            ),
        )
    }

    @Test
    fun `sem PIN definido nada exige desbloqueio`() {
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(child, hasPin = false, targetIsRestricted = false, enteringSettings = false),
        )
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(child, hasPin = false, targetIsRestricted = true, enteringSettings = true),
        )
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(guest, hasPin = false, targetIsRestricted = false, enteringSettings = true),
        )
    }

    @Test
    fun `Admin nunca e gate e restrito-para-restrito nao pede PIN`() {
        // Já em Admin: entrar em Definições ou trocar de perfil não pede desbloqueio.
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(admin, hasPin = true, targetIsRestricted = false, enteringSettings = true),
        )
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(admin, hasPin = true, targetIsRestricted = true, enteringSettings = false),
        )
        // Restrito → outro restrito: continua dentro do âmbito restrito, sem PIN.
        assertFalse(
            ProfilePinPolicy.requiresPinUnlock(child, hasPin = true, targetIsRestricted = true, enteringSettings = false),
        )
    }

    // ------------------------------------------------------------------ take(30)
    @Test
    fun `lista de apps de perfis nao tem teto silencioso`() {
        val source = locate("ui/components/ProfilesParentalDialog.kt").readText()
        assertFalse(
            "ProfilesParentalDialog não pode limitar a lista com .take(30)",
            source.contains(".take(30)"),
        )
        assertTrue("deve usar lista preguiçosa para todas as apps", source.contains("LazyColumn"))
        assertTrue(source.contains("items(apps"))
    }

    // ------------------------------------------------------------------ fail-closed
    @Test
    fun `cifra falha fechado sem provider de chave`() {
        val cipher = SecureTokenCipher(FailingKeyProvider)
        val out = cipher.encrypt("segredo-tmdb-123")
        assertEquals("", out)
        assertFalse(cipher.isEncrypted(out))
        assertTrue(cipher.lastEncryptFailure != null)
    }

    @Test
    fun `cifra falha fechado com provider que lanca`() {
        val cipher = SecureTokenCipher(ThrowingKeyProvider)
        val out = cipher.encrypt("segredo-simkl-456")
        assertEquals("", out)
        assertTrue(cipher.lastEncryptFailure != null)
    }

    @Test
    fun `nunca devolve texto limpo em falha`() {
        val cipher = SecureTokenCipher(object : TokenKeyProvider {
            override fun getOrCreateEncryptKey(): Pair<String, SecretKey>? = null
            override fun getDecryptKey(slot: String): SecretKey? = null
        })
        val plain = "token-que-nao-pode-aparecer"
        val out = cipher.encrypt(plain)
        assertFalse(out.contains(plain))
        assertTrue(out.isEmpty())
        // Token vazio continua vazio (sem falha registada como erro de cifra).
        assertEquals("", cipher.encrypt("   "))
    }

    @Test
    fun `cifra e decifra com chave local`() {
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val provider = object : TokenKeyProvider {
            override fun getOrCreateEncryptKey(): Pair<String, SecretKey> = SecureTokenCipher.SLOT_LOCAL_AES to key
            override fun getDecryptKey(slot: String): SecretKey? = if (slot == SecureTokenCipher.SLOT_LOCAL_AES) key else null
        }
        val cipher = SecureTokenCipher(provider)
        val enc = cipher.encrypt("tok-abc")
        assertTrue(cipher.isEncrypted(enc))
        assertFalse(enc.contains("tok-abc"))
        assertEquals("tok-abc", cipher.decrypt(enc))
        assertEquals(null, cipher.lastEncryptFailure)
    }

    // ------------------------------------------------------------------ onboarding/tmdb
    @Test
    fun `titulo do passo do onboarding usa onSurface do scheme`() {
        val source = locate("ui/components/OnboardingSetupDialog.kt").readText()
        // O título dentro da folha (cardBg = scheme.sheetSurface) nunca pode ser branco fixo.
        assertFalse(
            "título do passo não pode continuar Color.White",
            source.contains("onboarding_language_title") && source.contains("color = Color.White,\n                        )\n                        Text(\n                            text = when (step)"),
        )
        assertTrue(source.contains("color = scheme.onSurface"))
    }

    @Test
    fun `TmdbTokenDialog usa host visual comum com restauro de foco`() {
        val source = locate("ui/components/TmdbTokenDialog.kt").readText()
        assertTrue(source.contains("PureGGlassDialogSurface"))
        assertTrue(source.contains("LocalPureGVisualScheme"))
        assertTrue(source.contains("onClosedFocusRequester"))
        assertTrue(source.contains("dismissOnBackPress = false"))
        assertTrue(source.contains("BackHandler"))
        // Sem superfícies hardcoded antigas.
        assertFalse(source.contains("RoundedCornerShape(22.dp)"))
        assertFalse(source.contains("PureGTokens.SurfacePanel"))
    }

    // ------------------------------------------------------------------ helpers
    private fun locate(relative: String): File {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
            File("../app/src/main/java/io/pureg/launcher/$relative"),
        )
        val found = candidates.firstOrNull { it.isFile }
        requireNotNull(found) { "ficheiro não encontrado: $relative (procurei em ${candidates.map { it.path }})" }
        return found
    }

    private object FailingKeyProvider : TokenKeyProvider {
        override fun getOrCreateEncryptKey(): Pair<String, SecretKey>? = null
        override fun getDecryptKey(slot: String): SecretKey? = null
    }

    private object ThrowingKeyProvider : TokenKeyProvider {
        override fun getOrCreateEncryptKey(): Pair<String, SecretKey>? =
            throw IllegalStateException("Keystore indisponível (teste)")
        override fun getDecryptKey(slot: String): SecretKey? = null
    }
}
