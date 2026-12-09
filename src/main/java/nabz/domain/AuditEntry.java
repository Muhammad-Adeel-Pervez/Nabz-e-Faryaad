package nabz.domain;

import java.time.LocalDateTime;

/** One line of the audit log: who did which important action, and when. The user is empty for a failed login. */
public class AuditEntry {
    private final int logId;
    private final LocalDateTime loggedAt;
    private final User user;
    private final String username;
    private final String action;
    private final String details;

    public AuditEntry(int logId, LocalDateTime loggedAt, User user, String username, String action, String details) {
        this.logId = logId;
        this.loggedAt = loggedAt;
        this.user = user;
        this.username = username;
        this.action = action;
        this.details = details;
    }

    public int getLogId() { return logId; }
    public LocalDateTime getLoggedAt() { return loggedAt; }
    public User getUser() { return user; }
    public String getUsername() { return username; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
}
