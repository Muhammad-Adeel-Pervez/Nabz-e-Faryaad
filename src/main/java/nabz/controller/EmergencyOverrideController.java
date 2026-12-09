package nabz.controller;

import nabz.domain.EmergencyOverride;
import nabz.domain.QueueEntry;
import nabz.domain.Receptionist;
import nabz.exception.ValidationException;
import nabz.repository.QueueRepository;
import nabz.service.QueueManager;

import java.util.List;
import java.util.Map;

/** UC-3 Perform Emergency Override. */
public class EmergencyOverrideController {
    private final QueueManager queueManager;
    private final QueueRepository queueRepo;
    private final Session session;
    private QueueEntry selectedEntry;
    private String reason;

    public EmergencyOverrideController(QueueManager queueManager, QueueRepository queueRepo, Session session) {
        this.queueManager = queueManager;
        this.queueRepo = queueRepo;
        this.session = session;
    }

    public List<QueueEntry> getWaitingPatients() {
        session.currentAs(Receptionist.class);
        return queueManager.getWaitingList();
    }

    public void selectPatient(int queueEntryId) {
        QueueEntry entry = queueRepo.findById(queueEntryId);
        if (entry == null || !entry.isWaiting()) {
            throw new ValidationException("Please select a waiting patient.");
        }
        selectedEntry = entry;
        reason = null;
    }

    /** Checks the reason and returns a summary for the receptionist to confirm. */
    public String enterReason(String reason) {
        requireSelection();
        EmergencyOverride.checkReason(reason);
        this.reason = reason.trim();
        return queueManager.previewOverride(selectedEntry, this.reason);
    }

    public QueueEntry confirmOverride() {
        Receptionist receptionist = session.currentAs(Receptionist.class);
        requireSelection();
        if (reason == null) {
            throw new ValidationException("Please write the reason first.");
        }
        QueueEntry entry = selectedEntry;
        entry.applyOverride(receptionist, reason);
        try {
            queueManager.reorder();
            queueRepo.save(entry);
        } catch (RuntimeException e) {
            entry.revertOverride();
            queueManager.reorder();
            throw e;
        }
        selectedEntry = null;
        reason = null;
        return entry;
    }

    public Map<QueueEntry, Integer> getUpdatedWaitTimes() { return queueManager.estimateAllWaits(); }

    private void requireSelection() {
        if (selectedEntry == null) {
            throw new ValidationException("Please select a patient first.");
        }
    }
}
