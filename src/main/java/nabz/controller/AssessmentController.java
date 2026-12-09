package nabz.controller;

import nabz.domain.PriorityResult;
import nabz.domain.QueueEntry;
import nabz.domain.SymptomAssessment;
import nabz.domain.TriageNurse;
import nabz.exception.ValidationException;
import nabz.repository.QueueRepository;
import nabz.repository.SymptomRepository;
import nabz.service.PriorityCalculator;
import nabz.service.QueueManager;

/**
 * Shared parent of the triage and reassessment controllers (Polymorphism, Protected Variations).
 * They share the body checks and the priority calculation. They differ only in selectPatient().
 */
public abstract class AssessmentController {
    protected final QueueManager queueManager;
    protected final QueueRepository queueRepo;
    protected final SymptomRepository symptomRepo;
    protected final PriorityCalculator calculator;
    protected final Session session;
    protected QueueEntry currentEntry;
    protected SymptomAssessment currentAssessment;

    protected AssessmentController(QueueManager queueManager, QueueRepository queueRepo,
                                   SymptomRepository symptomRepo, PriorityCalculator calculator, Session session) {
        this.queueManager = queueManager;
        this.queueRepo = queueRepo;
        this.symptomRepo = symptomRepo;
        this.calculator = calculator;
        this.session = session;
    }

    /** Starts the work on one waiting patient. Each child does it in its own way. */
    public abstract Object selectPatient(int queueEntryId);

    public void enterBodyChecks(double temperature, String bloodPressure, int pulse) {
        requireAssessment();
        currentAssessment.recordBodyChecks(temperature, bloodPressure, pulse);
    }

    public PriorityResult calculatePriority() {
        requireAssessment();
        PriorityResult result = calculator.calculate(currentAssessment);
        currentAssessment.applyPriority(result);
        afterPriority(result);
        return result;
    }

    /** Children can do extra work after the priority is known. */
    protected void afterPriority(PriorityResult result) {
    }

    protected TriageNurse nurse() { return session.currentAs(TriageNurse.class); }

    protected QueueEntry findWaitingEntry(int queueEntryId) {
        nurse();
        QueueEntry entry = queueRepo.findById(queueEntryId);
        if (entry == null || !entry.isWaiting()) {
            throw new ValidationException("Please select a waiting patient.");
        }
        return entry;
    }

    protected void requireAssessment() {
        if (currentEntry == null || currentAssessment == null) {
            throw new ValidationException("Please select a patient first.");
        }
    }

    /** Calculates again, adds the assessment to the patient, sorts the queue and saves. */
    protected QueueEntry applyAndSave() {
        requireAssessment();
        if (currentAssessment.getSymptomEntries().isEmpty()) {
            throw new ValidationException("Please add at least one symptom.");
        }
        calculatePriority();
        QueueEntry entry = currentEntry;
        SymptomAssessment assessment = currentAssessment;
        entry.applyAssessment(assessment);
        try {
            queueManager.reorder();
            queueRepo.save(entry);
        } catch (RuntimeException e) {
            entry.removeAssessment(assessment);
            queueManager.reorder();
            throw e;
        }
        currentEntry = null;
        currentAssessment = null;
        return entry;
    }

    /** All symptoms the nurse can choose from. */
    public java.util.List<nabz.domain.Symptom> getSymptoms() {
        return symptomRepo.findAll();
    }

    public QueueEntry getCurrentEntry() { return currentEntry; }
    public SymptomAssessment getCurrentAssessment() { return currentAssessment; }
}
