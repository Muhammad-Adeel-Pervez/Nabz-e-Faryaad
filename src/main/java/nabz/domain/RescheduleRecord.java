package nabz.domain;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** History line: an appointment was moved from one time to another. */
public class RescheduleRecord {
    private final LocalTime oldTime;
    private final LocalTime newTime;
    private final LocalDateTime changedAt;
    private final String reason;

    public RescheduleRecord(LocalTime oldTime, LocalTime newTime, LocalDateTime changedAt, String reason) {
        this.oldTime = oldTime;
        this.newTime = newTime;
        this.changedAt = changedAt;
        this.reason = reason;
    }

    public LocalTime getOldTime() { return oldTime; }
    public LocalTime getNewTime() { return newTime; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}
