package system.backend.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.stereotype.Component;

@Component
public class GoogleTokenVerifier {
    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);
    private final String webClientId;
    private final JwtDecoder decoder;

    @Autowired
    public GoogleTokenVerifier(@Value("${google.oauth.web-client-id:}") String webClientId) {
        this(webClientId, NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build());
    }

    GoogleTokenVerifier(String webClientId, JwtDecoder decoder) {
        this.webClientId = webClientId;
        this.decoder = decoder;
    }

    public GoogleIdentity verify(String idToken, String expectedNonce) {
        if (webClientId.isBlank()) {
            log.error("Google ID token verification unavailable reason=missing_web_client_id");
            throw new AuthUnavailableException("Google registration is not configured");
        }
        try {
            Jwt jwt = decoder.decode(idToken);
            String issuer = jwt.getIssuer() == null ? "" : jwt.getIssuer().toString();
            if (JwtValidators.createDefault().validate(jwt).hasErrors()) throw rejected("invalid_time_claims");
            if (!(issuer.equals("https://accounts.google.com") || issuer.equals("accounts.google.com")))
                throw rejected("invalid_issuer");
            if (!jwt.getAudience().contains(webClientId)) throw rejected("invalid_audience");
            if (!expectedNonce.equals(jwt.getClaimAsString("nonce"))) throw rejected("invalid_nonce");
            if (jwt.getSubject() == null || jwt.getSubject().isBlank()) throw rejected("missing_subject");
            String email = jwt.getClaimAsString("email");
            boolean emailVerified = Boolean.TRUE.equals(jwt.getClaim("email_verified"));
            String name = jwt.getClaimAsString("name");
            String picture = jwt.getClaimAsString("picture");
            log.info("Google ID token verified");
            return new GoogleIdentity(jwt.getSubject(), email, emailVerified, name, picture);
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Google ID token rejected reason=decode_failed exception={}", ex.getClass().getSimpleName());
            throw new InvalidGoogleTokenException();
        }
    }

    private InvalidGoogleTokenException rejected(String reason) {
        log.warn("Google ID token rejected reason={}", reason);
        return new InvalidGoogleTokenException();
    }
}
