package nabz.controller;

import nabz.domain.Appointment;
import nabz.domain.AppointmentStatus;
import nabz.domain.Consultation;
import nabz.domain.Doctor;
import nabz.domain.SymptomEntry;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.ConsultationRepository;
import nabz.repository.QueueRepository;

import java.time.LocalDate;
import java.util.List;

/** UC-8 Record Consultation. */
public class ConsultationController {
    private final AppointmentRepository appointmentRepo;
    private final ConsultationRepository consultationRepo;
    private final QueueRepository queueRepo;
    private final Session session;
    private Appointment currentAppointment;
    private Consultation lastConsultation;

    public ConsultationController(AppointmentRepository appointmentRepo, ConsultationRepository consultationRepo,
                                  QueueRepository queueRepo, Session session) {
        this.appointmentRepo = appointmentRepo;
        this.consultationRepo = consultationRepo;
        this.queueRepo = queueRepo;
        this.session = session;
    }

    /** The visit the doctor has called and not finished yet. Returns null if there is none. */
    public Appointment getMyActiveAppointment() {
        Doctor doctor = session.currentAs(Doctor.class);
        return doctor.getAppointments().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.IN_PROGRESS && a.getDate().equals(LocalDate.now()))
                .findFirst().orElse(null);
    }

    /** Opens the consultation and returns the old history of the patient. */
    public List<Consultation> openConsultation(int appointmentId) {
        Doctor doctor = session.currentAs(Doctor.class);
        Appointment appointment = appointmentRepo.findById(appointmentId);
        if (appointment == null || appointment.getDoctor() != doctor
                || appointment.getStatus() != AppointmentStatus.IN_PROGRESS) {
            throw new ValidationException("This patient is not in consultation with you.");
        }
        currentAppointment = appointment;
        return appointment.getPatient().getHistory();
    }

    public List<SymptomEntry> getTodaysSymptoms() {
        requireOpen();
        return currentAppointment.getTodaysSymptoms();
    }

    public Consultation saveConsultation(String findings, String diagnosis, String notes, LocalDate followUpDate) {
        requireOpen();
        Appointment appointment = currentAppointment;
        Consultation consultation = appointment.recordConsultation(findings, diagnosis, notes, followUpDate);
        appointment.markCompleted();
        try {
            consultationRepo.save(consultation);
            if (appointment.getQueueEntry() != null) {
                queueRepo.save(appointment.getQueueEntry());
            }
            appointmentRepo.save(appointment);
        } catch (RuntimeException e) {
            appointment.revertConsultation();
            throw e;
        }
        lastConsultation = consultation;
        currentAppointment = null;
        return consultation;
    }

    public Consultation getLastConsultation() { return lastConsultation; }

    private void requireOpen() {
        if (currentAppointment == null) {
            throw new ValidationException("Please open a consultation first.");
        }
    }
}
