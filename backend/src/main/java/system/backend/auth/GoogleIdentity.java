package system.backend.auth;

public record GoogleIdentity(String subject, String email, boolean emailVerified, String name, String pictureUrl) {
}
