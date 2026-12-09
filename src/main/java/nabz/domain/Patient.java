package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A patient. It creates its Appointments (Creator) and knows its own history (Information Expert). */
public class Patient {
    private final int patientId;
    private String name;
    private int age;
    private String gender;
    private String phone;
    private String address;
    private final List<Appointment> appointments = new ArrayList<>();

    public Patient(int patientId, String name, int age, String gender, String phone, String address) {
        this.patientId = patientId;
        setDetails(name, age, gender, phone, address);
    }

    public void setDetails(String name, int age, String gender, String phone, String address) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Patient name is required.");
        }
        if (age < 0 || age > 130) {
            throw new ValidationException("Age must be between 0 and 130.");
        }
        if (gender == null || gender.isBlank()) {
            throw new ValidationException("Gender is required.");
        }
        if (phone == null || !phone.matches("[0-9+\\- ]{7,20}")) {
            throw new ValidationException("Phone number must have 7 to 20 digits.");
        }
        this.name = name.trim();
        this.age = age;
        this.gender = gender;
        this.phone = phone.trim();
        this.address = address;
    }

    public Appointment bookAppointment(Doctor doctor, LocalDate date, LocalTime time, Receptionist receptionist) {
        if (doctor == null || date == null || time == null) {
            throw new ValidationException("Doctor, date and time are required.");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new ValidationException("You cannot book an appointment in the past.");
        }
        if (!doctor.isSlotFree(date, time)) {
            throw new ValidationException("This time slot is already taken. Please choose another slot.");
        }
        Appointment a = new Appointment(IdGenerator.next("appointment"), date, time, this, doctor, receptionist);
        addAppointment(a);
        doctor.addAppointment(a);
        return a;
    }

    public void addAppointment(Appointment a) {
        if (!appointments.contains(a)) {
            appointments.add(a);
        }
    }

    public void removeAppointment(Appointment a) {
        appointments.remove(a);
    }

    /** Old consultations, newest first. */
    public List<Consultation> getHistory() {
        List<Consultation> list = new ArrayList<>();
        for (Appointment a : appointments) {
            if (a.getConsultation() != null) {
                list.add(a.getConsultation());
            }
        }
        list.sort(Comparator.comparing(Consultation::getEndTime).reversed());
        return list;
    }

    /** Symptoms from earlier completed visits (used to find repeated symptoms). */
    public List<Symptom> getRecentSymptoms() {
        Map<Integer, Symptom> found = new LinkedHashMap<>();
        for (Appointment a : appointments) {
            if (a.getStatus() == AppointmentStatus.COMPLETED && a.getQueueEntry() != null) {
                for (SymptomAssessment sa : a.getQueueEntry().getAssessments()) {
                    for (SymptomEntry e : sa.getSymptomEntries()) {
                        found.put(e.getSymptom().getSymptomId(), e.getSymptom());
                    }
                }
            }
        }
        return new ArrayList<>(found.values());
    }

    public int getPatientId() { return patientId; }
    public String getName() { return name; }
    public int getAge() { return age; }
    public String getGender() { return gender; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public List<Appointment> getAppointments() { return new ArrayList<>(appointments); }

    @Override
    public String toString() { return name + " (" + phone + ")"; }
}
