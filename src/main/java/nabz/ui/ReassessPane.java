package nabz.ui;

import nabz.controller.ReassessmentController;
import nabz.domain.PriorityResult;
import nabz.domain.QueueEntry;
import nabz.domain.SymptomAssessment;

import java.util.List;

/** UC-5 Reassess Waiting Patient. */
public class ReassessPane extends AssessmentPane {
    private final ReassessmentController reassessment;

    public ReassessPane(ReassessmentController controller) {
        super("Reassess Waiting Patient", "Check again a patient who is still waiting. Update the symptoms and the body checks.",
                controller, 0, "Waiting patients who were already assessed", "Start reassessment");
        this.reassessment = controller;
        waitingTable.getColumns().add(UiUtil.column("Check again?", 170, (QueueEntry q) ->
                reassessment.isOverdue(q) ? "YES - waited " + reassessment.minutesSinceAssessment(q) + " min" : ""));
    }

    @Override
    protected List<QueueEntry> loadWaiting() {
        return reassessment.getWaitingList();
    }

    @Override
    protected void applySymptom(int symptomId, int severity) {
        reassessment.updateSymptom(symptomId, severity);
    }

    @Override
    protected QueueEntry saveNow(String note) {
        return reassessment.saveReassessment();
    }

    @Override
    protected void afterSelect(Object selectResult) {
        SymptomAssessment previous = (SymptomAssessment) selectResult;
        setPreviousText("Last assessment: " + previous.getPriorityLevel() + " (score " + previous.getPriorityScore() + ") at "
                + previous.getAssessedAt().format(UiUtil.TIME) + ". The old symptoms are copied below. Change what is different.");
        fillBodyChecks(previous);
    }

    @Override
    protected String extraResultText(PriorityResult result) {
        int old = reassessment.getOldScore();
        return "Before: score " + old + "   Now: score " + result.getScore()
                + (result.getScore() > old ? "   (worse)" : result.getScore() < old ? "   (better)" : "   (same)");
    }
}
