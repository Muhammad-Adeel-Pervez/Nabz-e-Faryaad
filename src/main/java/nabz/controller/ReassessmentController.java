package nabz.controller;

import nabz.domain.QueueEntry;
import nabz.domain.Symptom;
import nabz.domain.SymptomAssessment;
import nabz.exception.ValidationException;
import nabz.repository.QueueRepository;
import nabz.repository.SymptomRepository;
import nabz.repository.TriageRuleRepository;
import nabz.domain.TriageRule;
import nabz.service.PriorityCalculator;
import nabz.service.QueueManager;

import java.util.ArrayList;
import java.util.List;

/** UC-5 Reassess Waiting Patient. */
public class ReassessmentController extends AssessmentController {
    private final TriageRuleRepository ruleRepo;
    private int oldScore;

    public ReassessmentController(QueueManager queueManager, QueueRepository queueRepo, SymptomRepository symptomRepo,
                                  PriorityCalculator calculator, TriageRuleRepository ruleRepo, Session session) {
        super(queueManager, queueRepo, symptomRepo, calculator, session);
        this.ruleRepo = ruleRepo;
    }

    /** True when the patient has waited longer than the maximum wait of the priority level since the last assessment. */
    public boolean isOverdue(QueueEntry entry) {
        SymptomAssessment last = entry.getLatestAssessment();
        if (last == null || last.getPriorityLevel() == null) {
            return false;
        }
        for (TriageRule rule : ruleRepo.findAll()) {
            if (rule.getLevelName() == last.getPriorityLevel() && rule.getMaxWaitMinutes() > 0) {
                return java.time.Duration.between(last.getAssessedAt(), java.time.LocalDateTime.now()).toMinutes() > rule.getMaxWaitMinutes();
            }
        }
        return false;
    }

    public long minutesSinceAssessment(QueueEntry entry) {
        SymptomAssessment last = entry.getLatestAssessment();
        return last == null ? 0 : java.time.Duration.between(last.getAssessedAt(), java.time.LocalDateTime.now()).toMinutes();
    }

    /** Waiting patients who already have an assessment. */
    public List<QueueEntry> getWaitingList() {
        nurse();
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : queueManager.getWaitingList()) {
            if (q.getLatestAssessment() != null) {
                list.add(q);
            }
        }
        return list;
    }

    @Override
    public SymptomAssessment selectPatient(int queueEntryId) {
        QueueEntry entry = findWaitingEntry(queueEntryId);
        SymptomAssessment previous = entry.getLatestAssessment();
        if (previous == null) {
            throw new ValidationException("This patient has no assessment yet. Use Assess Patient Symptoms first.");
        }
        currentEntry = entry;
        currentAssessment = entry.beginReassessment(nurse());
        oldScore = previous.getPriorityScore();
        return previous;
    }

    /** Severity 0 removes the symptom. A symptom that is not there yet is added. */
    public void updateSymptom(int symptomId, int severity) {
        requireAssessment();
        boolean exists = currentAssessment.getSymptomEntries().stream()
                .anyMatch(e -> e.getSymptom().getSymptomId() == symptomId);
        if (exists) {
            currentAssessment.updateSymptom(symptomId, severity);
            return;
        }
        Symptom symptom = symptomRepo.findById(symptomId);
        if (symptom == null) {
            throw new ValidationException("Please choose a symptom.");
        }
        if (severity > 0) {
            currentAssessment.addSymptom(symptom, severity);
        }
    }

    public QueueEntry saveReassessment() {
        return applyAndSave();
    }

    public int getOldScore() { return oldScore; }
}
