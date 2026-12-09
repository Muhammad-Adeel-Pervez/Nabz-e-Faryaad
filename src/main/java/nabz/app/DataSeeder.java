package nabz.app;

import nabz.domain.*;
import nabz.repository.*;
import nabz.service.UserFactory;

import java.time.LocalTime;

/** Puts demo data into an empty database, so the app can be shown right away. */
final class DataSeeder {
    private DataSeeder() {
    }

    static Clinic seed(ClinicRepository clinicRepo, SpecialtyRepository specialtyRepo, UserRepository userRepo,
                       PatientRepository patientRepo, SymptomRepository symptomRepo, TriageRuleRepository ruleRepo,
                       UserFactory factory, AppointmentRepository appointmentRepo, QueueRepository queueRepo,
                       ConsultationRepository consultationRepo) {
        Clinic clinic = new Clinic(IdGenerator.next("clinic"), "Nabz e Faryaad Clinic", "Blue Area, Islamabad",
                LocalTime.of(8, 0), LocalTime.of(20, 0));
        clinicRepo.save(clinic);
        userRepo.setClinic(clinic);

        for (String s : new String[]{"General Medicine", "Pediatrics", "Cardiology", "Dermatology", "ENT"}) {
            specialtyRepo.save(new Specialty(IdGenerator.next("specialty"), s));
        }
        String days = "MON,TUE,WED,THU,FRI,SAT ";
        addUser(userRepo, clinic, factory.createUser("ADMIN", "Clinic Admin", "admin", "admin123", null, null));
        addUser(userRepo, clinic, factory.createUser("RECEPTIONIST", "Hina Raza", "reception", "recep123", null, null));
        addUser(userRepo, clinic, factory.createUser("NURSE", "Sana Malik", "nurse", "nurse123", null, null));
        addUser(userRepo, clinic, factory.createUser("DOCTOR", "Dr. Sara Khan", "drsara", "doctor123",
                specialtyRepo.findByName("General Medicine"), days + "09:00-17:00"));
        addUser(userRepo, clinic, factory.createUser("DOCTOR", "Dr. Ali Raza", "drali", "doctor123",
                specialtyRepo.findByName("General Medicine"), days + "10:00-18:00"));
        addUser(userRepo, clinic, factory.createUser("DOCTOR", "Dr. Hina Farooq", "drhina", "doctor123",
                specialtyRepo.findByName("Pediatrics"), days + "09:00-15:00"));
        addUser(userRepo, clinic, factory.createUser("DOCTOR", "Dr. Umar Siddiqui", "drumar", "doctor123",
                specialtyRepo.findByName("Cardiology"), days + "11:00-19:00"));

        String[][] symptoms = {{"Chest pain", "10"}, {"Difficulty breathing", "10"}, {"Severe bleeding", "10"},
                {"Loss of consciousness", "12"}, {"Allergic reaction", "6"}, {"High fever", "3"}, {"Abdominal pain", "3"},
                {"Dizziness", "3"}, {"Headache", "2"}, {"Vomiting", "2"}, {"Cough", "1"}, {"Sore throat", "1"},
                {"Body ache", "1"}, {"Skin rash", "1"}, {"Back pain", "1"}};
        for (String[] s : symptoms) {
            symptomRepo.save(new Symptom(IdGenerator.next("symptom"), s[0], Integer.parseInt(s[1])));
        }
        ruleRepo.save(new TriageRule(IdGenerator.next("rule"), PriorityLevel.LOW, 0, 9, 120));
        ruleRepo.save(new TriageRule(IdGenerator.next("rule"), PriorityLevel.MEDIUM, 10, 24, 60));
        ruleRepo.save(new TriageRule(IdGenerator.next("rule"), PriorityLevel.HIGH, 25, 49, 30));
        ruleRepo.save(new TriageRule(IdGenerator.next("rule"), PriorityLevel.CRITICAL, 50, 1000, 0));

        String[][] patients = {{"Ali Khan", "34", "Male", "0300-1234567", "F-8, Islamabad"},
                {"Ayesha Noor", "28", "Female", "0312-2345678", "G-10, Islamabad"},
                {"Bilal Ahmed", "45", "Male", "0333-3456789", "Satellite Town, Rawalpindi"},
                {"Fatima Zahra", "6", "Female", "0345-4567890", "I-8, Islamabad"},
                {"Usman Tariq", "60", "Male", "0321-5678901", "Bahria Town, Rawalpindi"}};
        for (String[] p : patients) {
            patientRepo.save(new Patient(IdGenerator.next("patient"), p[0], Integer.parseInt(p[1]), p[2], p[3], p[4]));
        }
        addHistory(userRepo, patientRepo, symptomRepo, appointmentRepo, queueRepo, consultationRepo);
        return clinic;
    }

    /**
     * Visits of the last 7 days, so the analytics reports and the patient history have something to show.
     * Ali Khan has two earlier visits with a cough, so a new cough is shown as a repeated symptom.
     */
    private static void addHistory(UserRepository userRepo, PatientRepository patientRepo, SymptomRepository symptomRepo,
                                   AppointmentRepository appointmentRepo, QueueRepository queueRepo,
                                   ConsultationRepository consultationRepo) {
        Receptionist receptionist = (Receptionist) userRepo.findByUsername("reception");
        TriageNurse nurse = (TriageNurse) userRepo.findByUsername("nurse");
        Doctor[] doctors = {(Doctor) userRepo.findByUsername("drsara"), (Doctor) userRepo.findByUsername("drali"),
                (Doctor) userRepo.findByUsername("drhina"), (Doctor) userRepo.findByUsername("drumar")};
        java.util.List<Patient> patients = patientRepo.findAll();
        Symptom cough = symptomRepo.findByName("Cough");
        String[] diagnoses = {"Common cold", "Seasonal allergy", "Viral fever", "Mild infection", "Muscle strain"};
        for (int day = 1; day <= 7; day++) {
            for (int i = 0; i < 6; i++) {
                Patient patient = patients.get((day + i) % patients.size());
                Doctor doctor = doctors[(day + i) % doctors.length];
                java.time.LocalDate date = java.time.LocalDate.now().minusDays(day);
                LocalTime time = LocalTime.of(9 + (i * 2 + day) % 8, (i * 10) % 60);
                Appointment appt = new Appointment(IdGenerator.next("appointment"), date, time, patient, doctor, receptionist);
                patient.addAppointment(appt);
                doctor.addAppointment(appt);
                appt.restoreState(time, AppointmentStatus.COMPLETED, i == 5);
                appointmentRepo.save(appt);

                java.time.LocalDateTime arrival = date.atTime(time);
                int waitMinutes = 5 + (day * 13 + i * 7) % 35;
                QueueEntry entry = new QueueEntry(IdGenerator.next("queue"), i + 1, arrival, appt);
                appt.restoreQueueEntry(entry);
                int score = (day + i) % 4 == 0 ? 12 : 3;
                if (patient.getName().equals("Ali Khan") && day <= 2) {
                    SymptomAssessment a = new SymptomAssessment(IdGenerator.next("assessment"), nurse);
                    a.addSymptom(cough, 2);
                    a.applyPriority(new PriorityResult(a.computeScore(), PriorityLevel.LOW));
                    entry.applyAssessment(a);
                    score = a.getPriorityScore();
                }
                if (day % 3 == 0 && i == 2) {
                    entry.applyOverride(receptionist, "Patient was in severe pain (demo data)");
                }
                entry.restoreState(arrival.plusMinutes(waitMinutes), score, 0, QueueStatus.DONE);
                queueRepo.save(entry);

                if (i < 3) {
                    Consultation c = new Consultation(IdGenerator.next("consultation"), arrival.plusMinutes(waitMinutes),
                            arrival.plusMinutes(waitMinutes + 15), "Checked and examined", diagnoses[(day + i) % diagnoses.length],
                            "Rest and fluids", null, appt);
                    appt.restoreConsultation(c);
                    consultationRepo.save(c);
                }
            }
        }
    }

    private static void addUser(UserRepository repo, Clinic clinic, User user) {
        repo.save(user);
        clinic.addEmployee(user);
    }
}
