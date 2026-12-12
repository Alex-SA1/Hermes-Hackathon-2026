package system.backend.auth.application;

public record GoogleIdentity(String subject, String email, boolean emailVerified, String name, String pictureUrl) {
}
