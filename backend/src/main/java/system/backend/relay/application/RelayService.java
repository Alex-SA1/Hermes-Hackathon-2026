package system.backend.relay.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthSessionService;
import system.backend.devices.application.DeviceService;
import system.backend.relay.persistence.entity.RelayMessage;
import system.backend.relay.persistence.entity.RelayReceipt;
import system.backend.relay.persistence.repository.RelayMessageRepository;
import system.backend.relay.persistence.repository.RelayReceiptRepository;
import system.backend.relay.persistence.repository.RelayStreamRepository;

/** Opaque transport. This service never parses or decrypts a message's contents. */
@Service
public class RelayService {
    private final AuthSessionService sessions;
    private final DeviceService devices;
    private final RelayStreamRepository streams;
    private final RelayReceiptRepository receipts;
    private final RelayMessageRepository messages;
    private final ApplicationEventPublisher events;

    public RelayService(AuthSessionService sessions, DeviceService devices, RelayStreamRepository streams,
            RelayReceiptRepository receipts, RelayMessageRepository messages, ApplicationEventPublisher events) {
        this.sessions = sessions; this.devices = devices; this.streams = streams;
        this.receipts = receipts; this.messages = messages; this.events = events;
    }

    @Transactional
    public UploadResult upload(UUID userId, String token, UploadRequest request) {
        UUID sender = currentDevice(userId, token);
        if (request == null || request.id() == null || request.recipientDeviceId() == null
                || request.nonce() == null || request.ciphertext() == null
                || sender.equals(request.recipientDeviceId()))
            throw new RelayException(RelayException.Reason.INVALID);
        byte[] nonce; byte[] cipher;
        try {
            nonce = Base64.getUrlDecoder().decode(request.nonce());
            cipher = Base64.getUrlDecoder().decode(request.ciphertext());
        } catch (IllegalArgumentException ex) { throw new RelayException(RelayException.Reason.INVALID); }
        if (nonce.length != 12 || cipher.length < 16 || cipher.length > 262_160
                || request.nonce().length() > 24 || request.ciphertext().length() > 350_000)
            throw new RelayException(RelayException.Reason.INVALID);
        if (!Base64.getUrlEncoder().withoutPadding().encodeToString(nonce).equals(request.nonce())
                || !Base64.getUrlEncoder().withoutPadding().encodeToString(cipher).equals(request.ciphertext()))
            throw new RelayException(RelayException.Reason.INVALID);
        String hash = digest(request.recipientDeviceId() + ":" + request.nonce() + ":" + request.ciphertext());
        var existing = receipts.findById(request.id());
        if (existing.isPresent()) return duplicate(existing.orElseThrow(), userId, sender, request, hash);
        if (!devices.isActiveOwned(userId, request.recipientDeviceId()))
            throw new RelayException(RelayException.Reason.INVALID);
        streams.ensureExists(request.recipientDeviceId());
        var stream = streams.lockForDevice(request.recipientDeviceId()).orElseThrow();
        existing = receipts.findById(request.id());
        if (existing.isPresent()) {
            return duplicate(existing.orElseThrow(), userId, sender, request, hash);
        }
        if (messages.countByRecipientDeviceId(request.recipientDeviceId()) >= 5_000)
            throw new RelayException(RelayException.Reason.FULL);
        long sequence = stream.nextSequence();
        receipts.save(new RelayReceipt(request.id(), userId, sender, request.recipientDeviceId(), sequence, hash));
        messages.save(new RelayMessage(request.id(), userId, sender, request.recipientDeviceId(), sequence,
                request.nonce(), request.ciphertext()));
        events.publishEvent(new RelayQueued(request.recipientDeviceId(), sequence));
        return new UploadResult(request.id(), sequence, false);
    }

    @Transactional(readOnly = true)
    public MessagePage fetch(UUID userId, String token, long after, int limit) {
        UUID deviceId = currentDevice(userId, token);
        if (after < 0 || limit < 1 || limit > 100) throw new RelayException(RelayException.Reason.INVALID);
        var stream = streams.findById(deviceId).orElse(null);
        if (stream != null && after > stream.getLastSequence()) throw new RelayException(RelayException.Reason.INVALID);
        if (stream == null && after > 0) throw new RelayException(RelayException.Reason.INVALID);
        long acknowledged = stream == null ? 0L : stream.getAcknowledgedSequence();
        long from = Math.max(after, acknowledged);
        var rows = messages.findByRecipientDeviceIdAndSequenceGreaterThanOrderBySequenceAsc(
                deviceId, from, PageRequest.of(0, limit + 1));
        boolean hasMore = rows.size() > limit;
        List<Envelope> page = rows.stream().limit(limit).map(m -> new Envelope(m.getId(), m.getSenderDeviceId(),
                m.getSequence(), m.getNonce(), m.getCiphertext(), m.getCreatedAt())).toList();
        return new MessagePage(page, page.isEmpty() ? from : page.getLast().sequence(), hasMore);
    }

    @Transactional
    public long acknowledge(UUID userId, String token, long cursor) {
        UUID deviceId = currentDevice(userId, token);
        if (cursor < 0) throw new RelayException(RelayException.Reason.INVALID);
        streams.ensureExists(deviceId);
        var stream = streams.lockForDevice(deviceId).orElseThrow();
        if (cursor > stream.getLastSequence()) throw new RelayException(RelayException.Reason.INVALID);
        stream.acknowledge(cursor);
        messages.deleteAcknowledged(deviceId, stream.getAcknowledgedSequence());
        return stream.getAcknowledgedSequence();
    }

    private UUID currentDevice(UUID userId, String token) {
        UUID deviceId = sessions.deviceForToken(token);
        if (!devices.isActiveOwned(userId, deviceId)) throw new RelayException(RelayException.Reason.FORBIDDEN);
        return deviceId;
    }

    private UploadResult duplicate(RelayReceipt old, UUID userId, UUID sender, UploadRequest request, String hash) {
        if (!old.getUserId().equals(userId) || !old.getSenderDeviceId().equals(sender)
                || !old.getRecipientDeviceId().equals(request.recipientDeviceId())
                || !old.getPayloadHash().equals(hash))
            throw new RelayException(RelayException.Reason.CONFLICT);
        return new UploadResult(request.id(), old.getSequence(), true);
    }

    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    public record UploadRequest(UUID id, UUID recipientDeviceId, String nonce, String ciphertext) { }
    public record UploadResult(UUID id, long sequence, boolean duplicate) { }
    public record Envelope(UUID id, UUID senderDeviceId, long sequence, String nonce, String ciphertext, Instant createdAt) { }
    public record MessagePage(List<Envelope> messages, long nextCursor, boolean hasMore) { }
    public record RelayQueued(UUID recipientDeviceId, long sequence) { }
}
