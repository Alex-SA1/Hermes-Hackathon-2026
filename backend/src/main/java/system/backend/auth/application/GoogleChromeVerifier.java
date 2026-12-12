package system.backend.auth.application;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Verifies the Chrome Identity API's Google access token with Google, including its OAuth client audience. */
@Component
public class GoogleChromeVerifier {
    private final String chromeClientId;
    private final RestClient google;

    public GoogleChromeVerifier(@Value("${google.oauth.chrome-client-id:}") String chromeClientId) {
        this.chromeClientId = chromeClientId;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(5_000);
        this.google = RestClient.builder().requestFactory(factory).build();
    }

    public String subject(String accessToken) {
        if (chromeClientId.isBlank()) throw new AuthUnavailableException("Chrome sign-in is not configured");
        if (accessToken == null || accessToken.isBlank() || accessToken.length() > 4096)
            throw new InvalidGoogleTokenException();
        try {
            // This endpoint is used only for the occasional pairing, never for every API request.
            @SuppressWarnings("unchecked")
            Map<String, Object> info = google.get().uri(uri -> uri.scheme("https")
                    .host("oauth2.googleapis.com").path("/tokeninfo")
                    .queryParam("access_token", accessToken).build())
                    .retrieve().body(Map.class);
            if (info == null || !chromeClientId.equals(info.get("aud"))
                    || !(" " + info.getOrDefault("scope", "") + " ").contains(" openid "))
                throw new InvalidGoogleTokenException();
            int secondsLeft = Integer.parseInt(String.valueOf(info.getOrDefault("expires_in", "0")));
            String sub = String.valueOf(info.getOrDefault("sub", ""));
            if (secondsLeft <= 0 || sub.isBlank() || sub.length() > 255)
                throw new InvalidGoogleTokenException();
            return sub;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) throw new InvalidGoogleTokenException();
            throw new AuthUnavailableException("Google verification is unavailable");
        } catch (RestClientException ex) {
            throw new AuthUnavailableException("Google verification is unavailable");
        } catch (NumberFormatException ex) {
            throw new InvalidGoogleTokenException();
        }
    }
}
