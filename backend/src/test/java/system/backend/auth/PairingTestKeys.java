package system.backend.auth;

import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

public final class PairingTestKeys {
    private PairingTestKeys() { }
    public static String publicKey() {
        try {
            var generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        } catch (GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }
}
