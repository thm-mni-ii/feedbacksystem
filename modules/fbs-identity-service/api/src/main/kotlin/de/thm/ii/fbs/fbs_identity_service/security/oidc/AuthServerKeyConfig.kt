package de.thm.ii.fbs.fbs_identity_service.security.oidc

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.security.interfaces.RSAPublicKey

@Configuration
class AuthorizationServerKeyConfig(
    private val signingKeyStoreProvider: SigningKeyStoreProvider
) {

    @Bean
    fun rsaKey(): RSAKey {

        val publicKey = signingKeyStoreProvider.certificate.publicKey

        check(publicKey is RSAPublicKey) {
            "Certificate for alias '${signingKeyStoreProvider.alias}' does not contain an RSA public key"
        }

        return RSAKey.Builder(publicKey)
            .privateKey(signingKeyStoreProvider.privateKey)
            .keyID(signingKeyStoreProvider.alias)
            .build()
    }

    @Bean
    fun jwkSource(rsaKey: RSAKey = rsaKey()): JWKSource<SecurityContext> {
        return ImmutableJWKSet(JWKSet(rsaKey))
    }
}
