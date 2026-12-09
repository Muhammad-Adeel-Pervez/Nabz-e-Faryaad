package nabz.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Consultation {
    private final int consultationId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final String findings;
    private final String diagnosis;
    private final String notes;
    private final LocalDate followUpDate;
    private final Appointment appointment;
    private Prescription prescription;

    public Consultation(int consultationId, LocalDateTime startTime, LocalDateTime endTime, String findings,
                        String diagnosis, String notes, LocalDate followUpDate, Appointment appointment) {
        this.consultationId = consultationId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.findings = findings;
        this.diagnosis = diagnosis;
        this.notes = notes;
        this.followUpDate = followUpDate;
        this.appointment = appointment;
    }

    /** A consultation has one prescription. If it exists already, the same one is returned. */
    public Prescription createPrescription() {
        if (prescription == null) {
            prescription = new Prescription(IdGenerator.next("prescription"), LocalDateTime.now(), this);
        }
        return prescription;
    }

    /** Used when data is loaded: creates the prescription with its saved id. */
    public Prescription createPrescriptionWithId(int id, LocalDateTime issuedAt) {
        prescription = new Prescription(id, issuedAt, this);
        return prescription;
    }

    public Patient getPatient() { return appointment.getPatient(); }

    public int getConsultationId() { return consultationId; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getFindings() { return findings; }
    public String getDiagnosis() { return diagnosis; }
    public String getNotes() { return notes; }
    public LocalDate getFollowUpDate() { return followUpDate; }
    public Appointment getAppointment() { return appointment; }
    public Prescription getPrescription() { return prescription; }
}
