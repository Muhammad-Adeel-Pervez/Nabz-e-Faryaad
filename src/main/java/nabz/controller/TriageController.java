package nabz.controller;

import nabz.domain.PriorityResult;
import nabz.domain.QueueEntry;
import nabz.domain.Symptom;
import nabz.exception.ValidationException;
import nabz.repository.QueueRepository;
import nabz.repository.SymptomRepository;
import nabz.service.PriorityCalculator;
import nabz.service.QueueManager;

import java.util.ArrayList;
import java.util.List;

/** UC-4 Assess Patient Symptoms. */
public class TriageController extends AssessmentController {
    public TriageController(QueueManager queueManager, QueueRepository queueRepo, SymptomRepository symptomRepo,
                            PriorityCalculator calculator, Session session) {
        super(queueManager, queueRepo, symptomRepo, calculator, session);
    }

    public List<QueueEntry> getPatientsForAssessment() {
        nurse();
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : queueManager.getWaitingList()) {
            if (q.getLatestAssessment() == null) {
                list.add(q);
            }
        }
        return list;
    }

    @Override
    public List<Symptom> selectPatient(int queueEntryId) {
        QueueEntry entry = findWaitingEntry(queueEntryId);
        if (entry.getLatestAssessment() != null) {
            throw new ValidationException("This patient is already assessed. Use Reassess Waiting Patient.");
        }
        currentEntry = entry;
        currentAssessment = entry.beginAssessment(nurse());
        return symptomRepo.findAll();
    }

    public void addSymptom(int symptomId, int severity) {
        requireAssessment();
        Symptom symptom = symptomRepo.findById(symptomId);
        if (symptom == null) {
            throw new ValidationException("Please choose a symptom.");
        }
        currentAssessment.addSymptom(symptom, severity);
    }

    /** Triage also looks for symptoms that came back from earlier visits. */
    @Override
    protected void afterPriority(PriorityResult result) {
        currentAssessment.detectRepeat(currentEntry.getPatient().getRecentSymptoms());
    }

    public QueueEntry saveAssessment(String note) {
        requireAssessment();
        currentAssessment.setNote(note);
        return applyAndSave();
    }
}
