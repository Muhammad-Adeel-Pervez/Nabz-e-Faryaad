package nabz.controller;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.DoctorRepository;
import nabz.repository.PatientRepository;
import nabz.repository.SpecialtyRepository;
import nabz.service.AppointmentScheduler;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** UC-1 Book Appointment. Only receives the events and delegates (GRASP Controller). */
public class BookingController {
    private final PatientRepository patientRepo;
    private final DoctorRepository doctorRepo;
    private final AppointmentRepository appointmentRepo;
    private final AppointmentScheduler scheduler;
    private final SpecialtyRepository specialtyRepo;
    private final Session session;
    private Doctor suggestedDoctor;

    public BookingController(PatientRepository patientRepo, DoctorRepository doctorRepo,
                             AppointmentRepository appointmentRepo, AppointmentScheduler scheduler,
                             SpecialtyRepository specialtyRepo, Session session) {
        this.patientRepo = patientRepo;
        this.doctorRepo = doctorRepo;
        this.appointmentRepo = appointmentRepo;
        this.scheduler = scheduler;
        this.specialtyRepo = specialtyRepo;
        this.session = session;
    }

    public List<Specialty> getSpecialties() {
        return specialtyRepo.findAll();
    }

    public Patient searchPatient(String searchText) {
        return patientRepo.search(searchText);
    }

    /** Extension: the patient is not found, so the receptionist adds a new patient. */
    public Patient registerPatient(String name, int age, String gender, String phone, String address) {
        session.currentAs(Receptionist.class);
        Patient patient = new Patient(IdGenerator.next("patient"), name, age, gender, phone, address);
        patientRepo.save(patient);
        return patient;
    }

    public Map<Doctor, List<LocalTime>> getAvailableSlots(String specialty, LocalDate date) {
        Map<Doctor, List<LocalTime>> availability = scheduler.getAvailableSlots(specialty, date);
        suggestedDoctor = scheduler.suggestDoctor(availability);
        return availability;
    }

    public Doctor getSuggestedDoctor() { return suggestedDoctor; }

    public int bookAppointment(int patientId, int doctorId, LocalDate date, LocalTime time) {
        Receptionist receptionist = session.currentAs(Receptionist.class);
        Patient patient = patientRepo.findById(patientId);
        if (patient == null) {
            throw new ValidationException("Please select a patient first.");
        }
        Doctor doctor = doctorRepo.findById(doctorId);
        if (doctor == null) {
            throw new ValidationException("Please select a doctor and a time slot.");
        }
        Appointment appointment = patient.bookAppointment(doctor, date, time, receptionist);
        return save(appointment, patient, doctor);
    }

    /** Extension of UC-2: a patient with no appointment is booked for right now. */
    public int bookWalkIn(int patientId, int doctorId) {
        Receptionist receptionist = session.currentAs(Receptionist.class);
        Patient patient = patientRepo.findById(patientId);
        Doctor doctor = doctorRepo.findById(doctorId);
        if (patient == null || doctor == null) {
            throw new ValidationException("Please select a patient and a doctor.");
        }
        LocalTime time = LocalTime.now().withSecond(0).withNano(0);
        for (int i = 0; i < 120 && !doctor.isSlotFree(LocalDate.now(), time); i++) {
            time = time.plusMinutes(1);
        }
        Appointment appointment = patient.bookAppointment(doctor, LocalDate.now(), time, receptionist);
        appointment.setWalkIn(true);
        return save(appointment, patient, doctor);
    }

    private int save(Appointment appointment, Patient patient, Doctor doctor) {
        try {
            appointmentRepo.save(appointment);
        } catch (RuntimeException e) {
            patient.removeAppointment(appointment);
            doctor.removeAppointment(appointment);
            throw e;
        }
        return appointment.getAppointmentId();
    }
}
