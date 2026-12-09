package nabz.controller;

import nabz.domain.Appointment;
import nabz.domain.Doctor;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.DoctorRepository;
import nabz.service.AppointmentScheduler;

import java.time.LocalTime;
import java.util.List;

/** UC-6 Reschedule Delayed Appointments. The System Timer is the actor. */
public class SchedulingController {
    private final AppointmentScheduler scheduler;
    private final DoctorRepository doctorRepo;
    private final AppointmentRepository appointmentRepo;

    public SchedulingController(AppointmentScheduler scheduler, DoctorRepository doctorRepo,
                                AppointmentRepository appointmentRepo) {
        this.scheduler = scheduler;
        this.doctorRepo = doctorRepo;
        this.appointmentRepo = appointmentRepo;
    }

    public List<Doctor> checkDelays(LocalTime currentTime) {
        return scheduler.findDelayedDoctors(currentTime);
    }

    public List<Appointment> rescheduleAppointments(int doctorId, int delayMinutes) {
        Doctor doctor = doctorRepo.findById(doctorId);
        if (doctor == null || delayMinutes <= 0) {
            throw new ValidationException("A doctor and a delay of more than 0 minutes are needed.");
        }
        List<Appointment> moved = scheduler.rescheduleAppointments(doctor, delayMinutes);
        for (Appointment a : moved) {
            appointmentRepo.save(a);
        }
        return moved;
    }
}
