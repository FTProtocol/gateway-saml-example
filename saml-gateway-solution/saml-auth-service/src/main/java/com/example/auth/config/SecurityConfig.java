package com.example.auth.config;

import com.example.auth.service.JwtTokenService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.saml2.core.Saml2X509Credential;
import org.springframework.security.saml2.provider.service.authentication.Saml2AuthenticatedPrincipal;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistration;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.InMemoryRelyingPartyRegistrationRepository;
import java.io.ByteArrayInputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Collections;

/**
 * Spring Security configuration for SAML 2.0 authentication
 */
@Slf4j
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtTokenService jwtTokenService;

    @Value("${gateway.url:http://localhost:8080}")
    private String gatewayUrl;

    @Value("${security.saml2.relyingparty.registration.adfs.assertingparty.base64-certificate:}")
    private String adfsBase64Cert;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authz -> authz
                .requestMatchers("/actuator/health", "/error").permitAll()
                .anyRequest().authenticated()
            )
            .saml2Login(saml2 -> saml2
                .successHandler(saml2AuthenticationSuccessHandler())
            )
            .saml2Logout(saml2 -> saml2
                .logoutUrl("/auth/logout")
            );

        return http.build();
    }

    /**
     * Custom success handler that generates JWT token after successful SAML authentication
     * and redirects back to the gateway with the token
     */
    @Bean
    public AuthenticationSuccessHandler saml2AuthenticationSuccessHandler() {
        return (request, response, authentication) -> {
            if (authentication.getPrincipal() instanceof Saml2AuthenticatedPrincipal principal) {
                
                log.info("SAML authentication successful for user: {}", principal.getName());
                
                // Generate JWT token
                String jwtToken = jwtTokenService.generateToken(principal);
                
                // Get the original redirect URL from session or use default
                String redirectUrl = (String) request.getSession().getAttribute("REDIRECT_URL");
                if (redirectUrl == null || redirectUrl.isEmpty()) {
                    redirectUrl = gatewayUrl + "/";
                }
                
                // Redirect to gateway with JWT token as query parameter
                // In production, consider using a more secure method like:
                // 1. Setting an HTTP-only cookie
                // 2. Using a one-time exchange token
                // 3. Redirecting to a page that stores the token in localStorage
                
                response.setStatus(HttpServletResponse.SC_OK);
                response.setContentType("text/html");
                response.getWriter().write(
                    "<html><body>" +
                    "<h3>Authentication Successful</h3>" +
                    "<p>Redirecting...</p>" +
                    "<script>" +
                    "localStorage.setItem('jwt_token', '" + jwtToken + "');" +
                    "window.location.href = '" + redirectUrl + "';" +
                    "</script>" +
                    "</body></html>"
                );
                response.getWriter().flush();
            }
        };
    }

    /**
     * Loads the ADFS certificate from base64 property
     */
    public X509Certificate loadAdfsCertificate() {
        try {
            if (adfsBase64Cert == null || adfsBase64Cert.isBlank()) {
                log.warn("ADFS base64 certificate property is empty");
                return null;
            }
            byte[] decoded = Base64.getDecoder().decode(adfsBase64Cert.replaceAll("\\s", ""));
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(decoded));
        } catch (Exception e) {
            log.error("Failed to load ADFS certificate from base64 property", e);
            return null;
        }
    }

    @Bean
    public RelyingPartyRegistrationRepository relyingPartyRegistrationRepository() {
        X509Certificate adfsCert = loadAdfsCertificate();
        Saml2X509Credential verificationCredential = new Saml2X509Credential(adfsCert, Saml2X509Credential.Saml2X509CredentialType.VERIFICATION);
        RelyingPartyRegistration adfsRegistration = RelyingPartyRegistration
            .withRegistrationId("adfs")
            .assertingPartyDetails(party -> party
                .entityId("https://your-adfs-server/adfs/services/trust") // or from config
                .singleSignOnServiceLocation("https://your-adfs-server/adfs/ls/") // or from config
                .verificationX509Credentials(c -> c.add(verificationCredential))
            )
            .entityId("http://localhost:8081/saml2/service-provider-metadata/adfs") // or from config
            .assertionConsumerServiceLocation("http://localhost:8081/login/saml2/sso/adfs") // or from config
            .build();
        return new InMemoryRelyingPartyRegistrationRepository(adfsRegistration);
    }
}
