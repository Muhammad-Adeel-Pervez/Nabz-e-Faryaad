package nabz.service;

import nabz.domain.AuditEntry;
import nabz.domain.IdGenerator;
import nabz.domain.User;
import nabz.repository.AuditRepository;

import java.time.LocalDateTime;

/**
 * Writes the audit log (Pure Fabrication). Writing the log must never stop the real work,
 * so a problem here is only printed and the action goes on.
 */
public class AuditService {
    private final AuditRepository repo;

    public AuditService(AuditRepository repo) {
        this.repo = repo;
    }

    public void record(User user, String action, String details) {
        write(user, user == null ? null : user.getUsername(), action, details);
    }

    /** For a person who is not logged in (for example a failed login). */
    public void recordAnonymous(String username, String action, String details) {
        write(null, username, action, details);
    }

    private void write(User user, String username, String action, String details) {
        try {
            String text = details == null ? "" : details;
            if (text.length() > 300) {
                text = text.substring(0, 297) + "...";
            }
            String name = username == null ? "" : username;
            repo.save(new AuditEntry(IdGenerator.next("audit"), LocalDateTime.now(), user,
                    name.length() > 50 ? name.substring(0, 50) : name, action, text));
        } catch (RuntimeException e) {
            System.err.println("Audit log could not be written: " + e.getMessage());
        }
    }
}
