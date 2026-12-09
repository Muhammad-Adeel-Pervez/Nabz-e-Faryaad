package nabz.ui;

import nabz.controller.TriageController;
import nabz.domain.QueueEntry;

import java.util.List;

/** UC-4 Assess Patient Symptoms. */
public class AssessPane extends AssessmentPane {
    private final TriageController triage;

    public AssessPane(TriageController controller) {
        super("Assess Patient Symptoms", "Check each new patient: add the symptoms, the body checks, and get the priority.",
                controller, 1, "Patients waiting for assessment", "Start assessment");
        this.triage = controller;
    }

    @Override
    protected List<QueueEntry> loadWaiting() {
        return triage.getPatientsForAssessment();
    }

    @Override
    protected void applySymptom(int symptomId, int severity) {
        triage.addSymptom(symptomId, severity);
    }

    @Override
    protected QueueEntry saveNow(String note) {
        return triage.saveAssessment(note);
    }
}
