package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** A patient's place in the doctor's queue. It creates its assessments and its override (Creator). */
public class QueueEntry {
    private final int queueEntryId;
    private final int tokenNo;
    private final LocalDateTime arrivalTime;
    private LocalDateTime calledAt;
    private int priorityScore;
    private int queuePosition;
    private QueueStatus status = QueueStatus.WAITING;
    private final Appointment appointment;
    private final List<SymptomAssessment> assessments = new ArrayList<>();
    private EmergencyOverride override;

    public QueueEntry(int queueEntryId, int tokenNo, LocalDateTime arrivalTime, Appointment appointment) {
        this.queueEntryId = queueEntryId;
        this.tokenNo = tokenNo;
        this.arrivalTime = arrivalTime;
        this.appointment = appointment;
    }

    public SymptomAssessment beginAssessment(TriageNurse nurse) {
        return new SymptomAssessment(IdGenerator.next("assessment"), nurse);
    }

    /** The new assessment starts with a copy of the last one, so the nurse only changes what is different. */
    public SymptomAssessment beginReassessment(TriageNurse nurse) {
        SymptomAssessment previous = getLatestAssessment();
        if (previous == null) {
            throw new ValidationException("This patient has no assessment yet. Please assess first.");
        }
        return new SymptomAssessment(IdGenerator.next("assessment"), nurse, previous);
    }

    public SymptomAssessment getLatestAssessment() {
        return assessments.isEmpty() ? null : assessments.get(assessments.size() - 1);
    }

    public void applyAssessment(SymptomAssessment assessment) {
        assessments.add(assessment);
        this.priorityScore = assessment.getPriorityScore();
    }

    public EmergencyOverride applyOverride(Receptionist receptionist, String reason) {
        if (override != null) {
            throw new ValidationException("This patient was already moved to the front.");
        }
        if (status != QueueStatus.WAITING) {
            throw new ValidationException("Only a waiting patient can be moved to the front.");
        }
        override = new EmergencyOverride(IdGenerator.next("override"), reason, LocalDateTime.now(), receptionist);
        return override;
    }

    public void markCalled() {
        if (status != QueueStatus.WAITING) {
            throw new ValidationException("This patient is not waiting.");
        }
        status = QueueStatus.IN_CONSULTATION;
        calledAt = LocalDateTime.now();
        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
    }

    public void markDone() { status = QueueStatus.DONE; }

    // ----- undo helpers: used when saving to the database fails, so memory and database stay the same -----
    public void revertOverride() { override = null; }

    public void revertCall() {
        status = QueueStatus.WAITING;
        calledAt = null;
        appointment.setStatus(AppointmentStatus.CHECKED_IN);
    }

    public void removeAssessment(SymptomAssessment a) {
        assessments.remove(a);
        SymptomAssessment last = getLatestAssessment();
        this.priorityScore = last == null ? 0 : last.getPriorityScore();
    }

    public boolean isWaiting() { return status == QueueStatus.WAITING; }
    public boolean hasOverride() { return override != null; }
    public Patient getPatient() { return appointment.getPatient(); }
    public Doctor getDoctor() { return appointment.getDoctor(); }

    // ----- used by the repository and the queue manager -----
    public void restoreState(LocalDateTime calledAt, int priorityScore, int queuePosition, QueueStatus status) {
        this.calledAt = calledAt;
        this.priorityScore = priorityScore;
        this.queuePosition = queuePosition;
        this.status = status;
    }
    public void restoreAssessment(SymptomAssessment a) { assessments.add(a); }
    public void restoreOverride(EmergencyOverride o) { this.override = o; }
    public void setQueuePosition(int position) { this.queuePosition = position; }

    public int getQueueEntryId() { return queueEntryId; }
    public int getTokenNo() { return tokenNo; }
    public LocalDateTime getArrivalTime() { return arrivalTime; }
    public LocalDateTime getCalledAt() { return calledAt; }
    public int getPriorityScore() { return priorityScore; }
    public int getQueuePosition() { return queuePosition; }
    public QueueStatus getStatus() { return status; }
    public Appointment getAppointment() { return appointment; }
    public List<SymptomAssessment> getAssessments() { return new ArrayList<>(assessments); }
    public EmergencyOverride getOverride() { return override; }
}
