package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDateTime;

/** The record of one queue jump. The reason is always required. */
public class EmergencyOverride {
    private final int overrideId;
    private final String reason;
    private final LocalDateTime overrideTime;
    private final Receptionist performedBy;

    public static void checkReason(String reason) {
        if (reason == null || reason.trim().length() < 5) {
            throw new ValidationException("Please write a proper reason (at least 5 characters).");
        }
    }

    public EmergencyOverride(int overrideId, String reason, LocalDateTime overrideTime, Receptionist performedBy) {
        checkReason(reason);
        this.overrideId = overrideId;
        this.reason = reason.trim();
        this.overrideTime = overrideTime;
        this.performedBy = performedBy;
    }

    public int getOverrideId() { return overrideId; }
    public String getReason() { return reason; }
    public LocalDateTime getOverrideTime() { return overrideTime; }
    public Receptionist getPerformedBy() { return performedBy; }
}
