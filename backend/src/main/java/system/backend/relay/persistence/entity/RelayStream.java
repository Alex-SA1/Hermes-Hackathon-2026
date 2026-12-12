package system.backend.relay.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "relay_streams")
public class RelayStream {
    @Id @Column(name = "device_id") private UUID deviceId;
    @Column(name = "last_sequence", nullable = false) private long lastSequence;
    @Column(name = "acknowledged_sequence", nullable = false) private long acknowledgedSequence;
    protected RelayStream() { }
    public RelayStream(UUID deviceId) { this.deviceId = deviceId; }
    public long nextSequence() { return ++lastSequence; }
    public long getLastSequence() { return lastSequence; }
    public long getAcknowledgedSequence() { return acknowledgedSequence; }
    public void acknowledge(long sequence) { acknowledgedSequence = Math.max(acknowledgedSequence, sequence); }
}
