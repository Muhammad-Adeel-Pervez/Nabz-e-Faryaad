package nabz.domain;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** It contains its items (Creator) and knows what to print (Information Expert). */
public class Prescription {
    private final int prescriptionId;
    private LocalDateTime issuedAt;
    private String instructions;
    private final Consultation consultation;
    private final List<PrescriptionItem> items = new ArrayList<>();

    public Prescription(int prescriptionId, LocalDateTime issuedAt, Consultation consultation) {
        this.prescriptionId = prescriptionId;
        this.issuedAt = issuedAt;
        this.consultation = consultation;
    }

    public PrescriptionItem addItem(String medicineName, String dose, int timesPerDay, int days) {
        PrescriptionItem item = new PrescriptionItem(medicineName, dose, timesPerDay, days);
        items.add(item);
        return item;
    }

    public void setInstructions(String instructions) { this.instructions = instructions; }

    public void restoreIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }

    public Document generateDocument() {
        Appointment a = consultation.getAppointment();
        Document doc = new Document("Prescription No. " + prescriptionId);
        doc.addLine("Date: " + issuedAt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")));
        doc.addLine("Doctor: " + a.getDoctor().getName() + " (" + a.getDoctor().getSpecialty() + ")");
        doc.addLine("Patient: " + a.getPatient().getName() + ", age " + a.getPatient().getAge());
        doc.addLine("Diagnosis: " + consultation.getDiagnosis());
        doc.addLine("");
        doc.addLine("Medicines:");
        int n = 1;
        for (PrescriptionItem i : items) {
            doc.addLine("  " + n++ + ". " + i.getMedicineName() + ", " + i.getDose() + ", "
                    + i.getTimesPerDay() + " time(s) a day for " + i.getDays() + " day(s)");
        }
        if (instructions != null && !instructions.isBlank()) {
            doc.addLine("");
            doc.addLine("Instructions: " + instructions);
        }
        return doc;
    }

    public int getPrescriptionId() { return prescriptionId; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public String getInstructions() { return instructions; }
    public Consultation getConsultation() { return consultation; }
    public List<PrescriptionItem> getItems() { return new ArrayList<>(items); }
}
