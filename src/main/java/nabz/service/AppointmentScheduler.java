package nabz.service;

import nabz.domain.Appointment;
import nabz.domain.Doctor;
import nabz.exception.ValidationException;
import nabz.repository.DoctorRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/** Pure Fabrication: no single domain class owns scheduling across many doctors. */
public class AppointmentScheduler {
    /** A doctor is "late" when the first waiting patient has waited this many minutes past the expected time. */
    public static final int ALLOWED_DELAY_MINUTES = 10;

    private final DoctorRepository doctorRepo;

    public AppointmentScheduler(DoctorRepository doctorRepo) {
        this.doctorRepo = doctorRepo;
    }

    public Map<Doctor, List<LocalTime>> getAvailableSlots(String specialty, LocalDate date) {
        if (specialty == null || specialty.isBlank()) {
            throw new ValidationException("Please choose a specialty.");
        }
        if (date == null || date.isBefore(LocalDate.now())) {
            throw new ValidationException("Please choose today or a later date.");
        }
        Map<Doctor, List<LocalTime>> result = new LinkedHashMap<>();
        for (Doctor d : doctorRepo.findBySpecialty(specialty)) {
            List<LocalTime> slots = d.getFreeSlots(date);
            if (!slots.isEmpty()) {
                result.put(d, slots);
            }
        }
        return result;
    }

    /** Load balancing: the doctor with the most free slots (the least busy) is suggested. */
    public Doctor suggestDoctor(Map<Doctor, List<LocalTime>> availability) {
        return availability.entrySet().stream()
                .max(Comparator.<Map.Entry<Doctor, List<LocalTime>>>comparingInt(e -> e.getValue().size())
                        .thenComparing(e -> -e.getKey().getUserId()))
                .map(Map.Entry::getKey).orElse(null);
    }

    public List<Doctor> findDelayedDoctors(LocalTime now) {
        List<Doctor> late = new ArrayList<>();
        for (Doctor d : doctorRepo.findAll()) {
            if (d.getDelayMinutes(now) >= ALLOWED_DELAY_MINUTES) {
                late.add(d);
            }
        }
        return late;
    }

    public List<Appointment> rescheduleAppointments(Doctor doctor, int delayMinutes) {
        List<Appointment> moved = new ArrayList<>();
        for (Appointment a : doctor.getPendingAppointments(LocalTime.now())) {
            a.reschedule(delayMinutes);
            moved.add(a);
        }
        return moved;
    }
}
