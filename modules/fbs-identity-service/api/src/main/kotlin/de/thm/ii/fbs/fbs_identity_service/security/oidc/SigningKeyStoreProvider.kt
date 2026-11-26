package de.thm.ii.fbs.fbs_identity_service.security.oidc

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.math.BigInteger
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Date

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPrivateKey

/**
 * Loads the OIDC signing key and its certificate from a PKCS#12 keystore.
 * If the keystore does not exist and auto-generation is enabled (local development only),
 * a new RSA key pair with a self-signed certificate is generated and saved first.
 */

@Component
class SigningKeyStoreProvider(
    @param:Value("\${security.oidc.signing-key.location}")
    private val location: String,

    @param:Value("\${security.oidc.signing-key.store-password}")
    private val storePassword: String,

    @param:Value("\${security.oidc.signing-key.alias}")
    val alias: String,

    @param:Value("\${security.oidc.signing-key.key-password}")
    private val keyPassword: String,

    @param:Value("\${security.oidc.signing-key.auto-generate:false}")
    private val autoGenerate: Boolean
){
    private val log = LoggerFactory.getLogger(SigningKeyStoreProvider::class.java)

    private val keyStore: KeyStore = loadKeyStore()

    val privateKey: RSAPrivateKey = loadPrivateKey()

    val certificate: X509Certificate = loadCertificate()

    private fun loadKeyStore(): KeyStore {
        val path = Path.of(location)
        if (!Files.exists(path)) {
            check(autoGenerate) {
                "No signing keystore found at $path. Provide one or set " +
                "OIDC_SIGNING_KEY_AUTO_GENERATE=true (local development only)."
            }
            generateKeyStore(path)
        }
        val keyStore = KeyStore.getInstance("PKCS12")
        Files.newInputStream(path).use { keyStore.load(it, storePassword.toCharArray()) }
        return keyStore
    }

    private fun loadPrivateKey(): RSAPrivateKey {
        val key = checkNotNull(keyStore.getKey(alias, keyPassword.toCharArray())) {
            "No key found for alias '$alias'"
        }
        check(key is RSAPrivateKey) { "Key for alias '$alias' is not an RSA private key" }
        return key
    }

    private fun loadCertificate(): X509Certificate {
        val certificate = checkNotNull(keyStore.getCertificate(alias) as? X509Certificate) {
            "No X509 certificate found for alias '$alias'"
        }
        return certificate
    }

    private fun generateKeyStore(path: Path) {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_SIZE) }.generateKeyPair()

        val name = X500Name(CERTIFICATE_NAME)
        val now = Instant.now()
        val certificateHolder = JcaX509v3CertificateBuilder(
            name,
            BigInteger(SERIAL_BITS, SecureRandom()),
            Date.from(now),
            Date.from(now.plus(CERTIFICATE_VALIDITY)),
            name,
            keyPair.public
        ).build(JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private))
        val certificate = JcaX509CertificateConverter().getCertificate(certificateHolder)

        val keyStore = KeyStore.getInstance("PKCS12").apply { load(null, null) }
        keyStore.setKeyEntry(alias, keyPair.private, keyPassword.toCharArray(), arrayOf(certificate))

        Files.createDirectories(path.parent)
        Files.createFile(path, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        Files.newOutputStream(path).use { keyStore.store(it, storePassword.toCharArray()) }
        log.info("Generated new signing keystore and saved it to {}", path)
    }

    companion object {
        private const val KEY_SIZE = 4096
        private const val SERIAL_BITS = 64
        private const val CERTIFICATE_NAME = "CN=fbs-identity, OU=Feedbacksystem, O=THM, C=DE"
        private val CERTIFICATE_VALIDITY = Duration.ofDays(3650)
    }
}