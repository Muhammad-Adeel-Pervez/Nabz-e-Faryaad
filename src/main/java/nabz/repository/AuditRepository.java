package nabz.repository;

import nabz.domain.AuditEntry;
import nabz.domain.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The audit log (table AUDIT_LOG). Lines are only added, never changed or deleted. */
public class AuditRepository extends BaseRepository<AuditEntry> {
    private final UserRepository userRepo;

    public AuditRepository(DataSource ds, UserRepository userRepo) {
        super(ds);
        this.userRepo = userRepo;
    }

    @Override protected int idOf(AuditEntry e) { return e.getLogId(); }

    @Override
    protected void persist(AuditEntry e) {
        dataSource.update("INSERT INTO AUDIT_LOG (log_id, logged_at, user_id, username, action, details) VALUES (?, ?, ?, ?, ?, ?)",
                e.getLogId(), e.getLoggedAt(), e.getUser() == null ? null : e.getUser().getUserId(), e.getUsername(),
                e.getAction(), e.getDetails());
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM AUDIT_LOG WHERE log_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (AuditEntry e : dataSource.query("SELECT * FROM AUDIT_LOG ORDER BY log_id", rs -> {
            Integer userId = DataSource.readInt(rs, "user_id");
            User u = userId == null ? null : userRepo.findById(userId);
            return new AuditEntry(rs.getInt("log_id"), DataSource.readDateTime(rs, "logged_at"), u, rs.getString("username"),
                    rs.getString("action"), rs.getString("details"));
        })) {
            records.put(e.getLogId(), e);
        }
        seedIds("audit");
    }

    /** Lines from one date to another (both included) that contain the text (in user, action or details). Newest first. */
    public List<AuditEntry> search(LocalDate from, LocalDate to, String text, int limit) {
        String t = text == null ? "" : text.trim().toLowerCase();
        List<AuditEntry> list = new ArrayList<>();
        for (AuditEntry e : records.values()) {
            LocalDate d = e.getLoggedAt().toLocalDate();
            if (d.isBefore(from) || d.isAfter(to)) {
                continue;
            }
            String line = (e.getUsername() + " " + e.getAction() + " " + e.getDetails()).toLowerCase();
            if (t.isEmpty() || line.contains(t)) {
                list.add(e);
            }
        }
        list.sort(Comparator.comparing(AuditEntry::getLoggedAt).thenComparing(AuditEntry::getLogId).reversed());
        return list.size() > limit ? new ArrayList<>(list.subList(0, limit)) : list;
    }
}
