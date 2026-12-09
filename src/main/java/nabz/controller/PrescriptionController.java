package nabz.controller;

import nabz.domain.Consultation;
import nabz.domain.Doctor;
import nabz.domain.Document;
import nabz.domain.Prescription;
import nabz.exception.ValidationException;
import nabz.repository.ConsultationRepository;
import nabz.repository.PrescriptionRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** UC-9 Write Prescription. */
public class PrescriptionController {
    private final ConsultationRepository consultationRepo;
    private final PrescriptionRepository prescriptionRepo;
    private final Session session;
    private Prescription currentPrescription;

    public PrescriptionController(ConsultationRepository consultationRepo, PrescriptionRepository prescriptionRepo,
                                  Session session) {
        this.consultationRepo = consultationRepo;
        this.prescriptionRepo = prescriptionRepo;
        this.session = session;
    }

    /** Today's saved consultations of this doctor. */
    public List<Consultation> getTodaysConsultations() {
        Doctor doctor = session.currentAs(Doctor.class);
        List<Consultation> list = new ArrayList<>();
        for (Consultation c : consultationRepo.findAll()) {
            if (c.getAppointment().getDoctor() == doctor && c.getEndTime().toLocalDate().equals(LocalDate.now())) {
                list.add(c);
            }
        }
        return list;
    }

    /** Starts the prescription and returns the earlier prescriptions of the patient. */
    public List<Prescription> startPrescription(int consultationId) {
        Doctor doctor = session.currentAs(Doctor.class);
        Consultation consultation = consultationRepo.findById(consultationId);
        if (consultation == null || consultation.getAppointment().getDoctor() != doctor) {
            throw new ValidationException("Please choose one of your consultations.");
        }
        currentPrescription = consultation.createPrescription();
        return prescriptionRepo.findByPatient(consultation.getPatient());
    }

    public void addMedicine(String medicineName, String dose, int timesPerDay, int days) {
        requireStarted();
        currentPrescription.addItem(medicineName, dose, timesPerDay, days);
    }

    public int savePrescription(String instructions) {
        requireStarted();
        if (currentPrescription.getItems().isEmpty()) {
            throw new ValidationException("Please add at least one medicine.");
        }
        currentPrescription.setInstructions(instructions);
        prescriptionRepo.save(currentPrescription);
        return currentPrescription.getPrescriptionId();
    }

    public Document printPrescription(int prescriptionId) {
        Prescription prescription = prescriptionRepo.findById(prescriptionId);
        if (prescription == null) {
            throw new ValidationException("Prescription not found. Please save it first.");
        }
        return prescription.generateDocument();
    }

    public Prescription getCurrentPrescription() { return currentPrescription; }

    private void requireStarted() {
        if (currentPrescription == null) {
            throw new ValidationException("Please choose a consultation first.");
        }
    }
}
