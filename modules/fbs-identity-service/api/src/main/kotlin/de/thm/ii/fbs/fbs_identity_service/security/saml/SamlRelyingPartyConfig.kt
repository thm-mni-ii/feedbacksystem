package de.thm.ii.fbs.fbs_identity_service.security.saml

import de.thm.ii.fbs.fbs_identity_service.security.oidc.SigningKeyStoreProvider
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.saml2.core.Saml2X509Credential
import org.springframework.security.saml2.provider.service.registration.InMemoryRelyingPartyRegistrationRepository
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistration
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrations

@Configuration
@ConditionalOnProperty(prefix = "app.saml", name = ["enabled"], havingValue = "true")
class SamlRelyingPartyConfig(
    @param:Value("\${app.saml.registration-id:keycloak}")
    private val registrationId: String,

    @param:Value("\${app.saml.idp-metadata-uri:}")
    private val idpMetadataUri: String,

    @param:Value("\${app.saml.idp-entity-id:}")
    private val idpEntityId: String,

    @param:Value("\${app.saml.idp-sso-url:}")
    private val idpSsoUrl: String,

    @param:Value("\${app.saml.sp-entity-id:}")
    private val spEntityId: String,

    @param:Value("\${app.saml.acs-url:}")
    private val spAcsUrl: String,

    @param:Value("\${app.saml.sign-request:false}")
    private val signRequest: Boolean,

    @param:Value("\${app.frontend.base-url:https://localhost}")
    private val frontendBaseUrl: String,

    private val signingKeyStoreProvider: SigningKeyStoreProvider
) {
    private val log = LoggerFactory.getLogger(SamlRelyingPartyConfig::class.java)

    @Bean
    fun relyingPartyRegistrationRepository(): RelyingPartyRegistrationRepository {
        val signingCredential = Saml2X509Credential(
            signingKeyStoreProvider.privateKey,
            signingKeyStoreProvider.certificate,
            Saml2X509Credential.Saml2X509CredentialType.SIGNING,
            Saml2X509Credential.Saml2X509CredentialType.DECRYPTION
        )

        val entityId = if (spEntityId.isNotBlank()) {
            spEntityId
        } else {
            "${frontendBaseUrl.trimEnd('/')}/saml2/metadata/$registrationId"
        }

        val acsUrl = if (spAcsUrl.isNotBlank()) {
            spAcsUrl
        } else if (frontendBaseUrl.isNotBlank()) {
            "${frontendBaseUrl.trimEnd('/')}/login/saml2/sso/$registrationId"
        } else {
            "{baseUrl}/login/saml2/sso/{registrationId}"
        }

        val builder: RelyingPartyRegistration.Builder = if (idpMetadataUri.isNotBlank()) {
            RelyingPartyRegistrations.fromMetadataLocation(idpMetadataUri)
        } else {
            val defaultIdpEntityId = if (idpEntityId.isNotBlank()) idpEntityId else "https://idp.thm.de/idp/shibboleth"
            val defaultSsoUrl = if (idpSsoUrl.isNotBlank()) idpSsoUrl else "https://idp.thm.de/idp/profile/SAML2/Redirect/SSO"
            RelyingPartyRegistration.withRegistrationId(registrationId)
                .assertingPartyDetails { party ->
                    party.entityId(defaultIdpEntityId)
                    party.singleSignOnServiceLocation(defaultSsoUrl)
                    party.wantAuthnRequestsSigned(false)
                }
        }

        val registrationBuilder = builder
            .registrationId(registrationId)
            .entityId(entityId)
            .assertionConsumerServiceLocation(acsUrl)
            .decryptionX509Credentials { it.add(signingCredential) }

        if (signRequest) {
            registrationBuilder.signingX509Credentials { it.add(signingCredential) }
        }

        val registration = registrationBuilder.build()

        log.info(
            "Initialized SAML 2.0 RelyingPartyRegistration for registration-id '{}' with entity-id '{}', acs-url '{}', sign-request: {}",
            registrationId,
            entityId,
            acsUrl,
            signRequest
        )

        return InMemoryRelyingPartyRegistrationRepository(registration)
    }
}
