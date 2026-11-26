package de.thm.ii.fbs.fbs_identity_service.security.oidc

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermissions
import java.security.interfaces.RSAPublicKey
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SigningKeyStoreProviderTest {

    @TempDir
    lateinit var tempDir: Path

    private val testKeyStoreLocation =
        Paths.get(
            requireNotNull(
                javaClass.classLoader.getResource("identity-signing-test.p12")
            ).toURI()
        ).toString()

    private fun provider(location: String, alias: String = "identity-signing-test", autoGenerate: Boolean = false) =
        SigningKeyStoreProvider(
            location = location,
            storePassword = "changeit",
            alias = alias,
            keyPassword = "changeit",
            autoGenerate = autoGenerate
        )

    @Test
    fun `loads key and certificate from existing keystore`() {
        val provider = provider(testKeyStoreLocation)

        assertEquals("RSA", provider.privateKey.algorithm)
        assertTrue(provider.certificate.publicKey is RSAPublicKey)
    }

    @Test
    fun `fails when configured key alias does not exist`() {
        val exception = assertThrows(IllegalStateException::class.java) {
            provider(testKeyStoreLocation, alias = "missing-alias")
        }

        assertTrue(exception.message!!.contains("No key found for alias 'missing-alias'"))
    }

    @Test
    fun `fails when keystore is missing and auto-generation is disabled`() {
        val location = tempDir.resolve("secret/identity-signing-key.p12")

        val exception = assertThrows(IllegalStateException::class.java) {
            provider(location.toString())
        }

        assertTrue(exception.message!!.contains("OIDC_SIGNING_KEY_AUTO_GENERATE"))
        assertTrue(Files.notExists(location))
    }

    @Test
    fun `generates keystore when missing and reuses it on the next start`() {
        val location = tempDir.resolve("secrets/identity-signing-key.p12")

        val first = provider(location.toString(), alias = "identity-signing", autoGenerate = true)

        assertTrue(Files.exists(location))
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(location)))
        assertEquals(4096, (first.certificate.publicKey as RSAPublicKey).modulus.bitLength())

        val second = provider(location.toString(), alias = "identity-signing", autoGenerate = true)

        assertEquals(first.certificate.publicKey, second.certificate.publicKey)
    }
}