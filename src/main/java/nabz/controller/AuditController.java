package nabz.controller;

import nabz.domain.AuditEntry;
import nabz.domain.ClinicAdmin;
import nabz.exception.ValidationException;
import nabz.repository.AuditRepository;

import java.time.LocalDate;
import java.util.List;

/** The admin reads the audit log. */
public class AuditController {
    public static final int MAX_ROWS = 1000;

    private final AuditRepository repo;
    private final Session session;

    public AuditController(AuditRepository repo, Session session) {
        this.repo = repo;
        this.session = session;
    }

    public List<AuditEntry> search(LocalDate from, LocalDate to, String text) {
        session.currentAs(ClinicAdmin.class);
        if (from == null || to == null) {
            throw new ValidationException("Please choose the first and the last date.");
        }
        if (to.isBefore(from)) {
            throw new ValidationException("The last date cannot be before the first date.");
        }
        return repo.search(from, to, text, MAX_ROWS);
    }
}
