package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** The centre of the visit flow. It creates its QueueEntry, Consultation and RescheduleRecords (Creator). */
public class Appointment {
    private final int appointmentId;
    private final LocalDate date;
    private final LocalTime scheduledTime;
    private LocalTime expectedTime;
    private AppointmentStatus status = AppointmentStatus.BOOKED;
    private boolean walkIn;
    private final Patient patient;
    private final Doctor doctor;
    private final Receptionist bookedBy;
    private QueueEntry queueEntry;
    private Consultation consultation;
    private final List<RescheduleRecord> history = new ArrayList<>();

    public Appointment(int appointmentId, LocalDate date, LocalTime scheduledTime,
                       Patient patient, Doctor doctor, Receptionist bookedBy) {
        this.appointmentId = appointmentId;
        this.date = date;
        this.scheduledTime = scheduledTime;
        this.expectedTime = scheduledTime;
        this.patient = patient;
        this.doctor = doctor;
        this.bookedBy = bookedBy;
    }

    /** Creates the queue entry when the patient arrives. */
    public void validateCheckIn() {
        if (status != AppointmentStatus.BOOKED && status != AppointmentStatus.RESCHEDULED) {
            throw new ValidationException("This patient is already checked in or the visit is closed.");
        }
        if (!date.equals(LocalDate.now())) {
            throw new ValidationException("Only today's appointments can be checked in.");
        }
    }

    public QueueEntry checkIn(int tokenNo) {
        validateCheckIn();
        queueEntry = new QueueEntry(IdGenerator.next("queue"), tokenNo, LocalDateTime.now(), this);
        status = AppointmentStatus.CHECKED_IN;
        return queueEntry;
    }

    /** Moves the expected time later because the doctor is running late. */
    public RescheduleRecord reschedule(int delayMinutes) {
        if (delayMinutes <= 0) {
            throw new ValidationException("Delay must be more than 0 minutes.");
        }
        LocalTime newTime = expectedTime.plusMinutes(delayMinutes);
        if (newTime.isBefore(expectedTime)) {
            newTime = LocalTime.of(23, 59);
        }
        RescheduleRecord record = new RescheduleRecord(expectedTime, newTime, LocalDateTime.now(),
                "Doctor running " + delayMinutes + " minutes late");
        history.add(record);
        expectedTime = newTime;
        if (status == AppointmentStatus.BOOKED) {
            status = AppointmentStatus.RESCHEDULED;
        }
        return record;
    }

    public Consultation recordConsultation(String findings, String diagnosis, String notes, LocalDate followUpDate) {
        if (consultation != null) {
            throw new ValidationException("This visit already has a consultation saved.");
        }
        if (diagnosis == null || diagnosis.isBlank()) {
            throw new ValidationException("Diagnosis is required.");
        }
        if (followUpDate != null && followUpDate.isBefore(LocalDate.now())) {
            throw new ValidationException("Follow up date cannot be in the past.");
        }
        LocalDateTime start = (queueEntry != null && queueEntry.getCalledAt() != null)
                ? queueEntry.getCalledAt() : LocalDateTime.now();
        consultation = new Consultation(IdGenerator.next("consultation"), start, LocalDateTime.now(),
                findings, diagnosis.trim(), notes, followUpDate, this);
        return consultation;
    }

    public void markCompleted() {
        status = AppointmentStatus.COMPLETED;
        if (queueEntry != null) {
            queueEntry.markDone();
        }
    }

    public List<SymptomEntry> getTodaysSymptoms() {
        if (queueEntry == null || queueEntry.getLatestAssessment() == null) {
            return new ArrayList<>();
        }
        return queueEntry.getLatestAssessment().getSymptomEntries();
    }

    // ----- undo helpers: used when saving to the database fails -----
    public void revertCheckIn() {
        queueEntry = null;
        status = AppointmentStatus.BOOKED;
    }

    public void revertConsultation() {
        consultation = null;
        status = AppointmentStatus.IN_PROGRESS;
        if (queueEntry != null) {
            queueEntry.restoreState(queueEntry.getCalledAt(), queueEntry.getPriorityScore(),
                    queueEntry.getQueuePosition(), QueueStatus.IN_CONSULTATION);
        }
    }

    public boolean isPending() {
        return status == AppointmentStatus.BOOKED || status == AppointmentStatus.CHECKED_IN
                || status == AppointmentStatus.RESCHEDULED;
    }

    // ----- used by the repository when data is loaded -----
    public void restoreState(LocalTime expectedTime, AppointmentStatus status, boolean walkIn) {
        this.expectedTime = expectedTime;
        this.status = status;
        this.walkIn = walkIn;
    }
    public void restoreQueueEntry(QueueEntry q) { this.queueEntry = q; }
    public void restoreConsultation(Consultation c) { this.consultation = c; }
    public void restoreHistory(RescheduleRecord r) { history.add(r); }

    public void setStatus(AppointmentStatus status) { this.status = status; }
    public void setWalkIn(boolean walkIn) { this.walkIn = walkIn; }

    public int getAppointmentId() { return appointmentId; }
    public LocalDate getDate() { return date; }
    public LocalTime getScheduledTime() { return scheduledTime; }
    public LocalTime getExpectedTime() { return expectedTime; }
    public AppointmentStatus getStatus() { return status; }
    public boolean isWalkIn() { return walkIn; }
    public Patient getPatient() { return patient; }
    public Doctor getDoctor() { return doctor; }
    public Receptionist getBookedBy() { return bookedBy; }
    public QueueEntry getQueueEntry() { return queueEntry; }
    public Consultation getConsultation() { return consultation; }
    public List<RescheduleRecord> getHistory() { return new ArrayList<>(history); }
}
