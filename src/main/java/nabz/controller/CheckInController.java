package nabz.controller;

import nabz.domain.Appointment;
import nabz.domain.QueueEntry;
import nabz.domain.Receptionist;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.QueueRepository;
import nabz.service.QueueManager;

/** UC-2 Check In Patient. */
public class CheckInController {
    private final AppointmentRepository appointmentRepo;
    private final QueueRepository queueRepo;
    private final QueueManager queueManager;
    private final Session session;
    private int expectedWait;

    public CheckInController(AppointmentRepository appointmentRepo, QueueRepository queueRepo,
                             QueueManager queueManager, Session session) {
        this.appointmentRepo = appointmentRepo;
        this.queueRepo = queueRepo;
        this.queueManager = queueManager;
        this.session = session;
    }

    public Appointment findAppointment(String searchText) {
        session.currentAs(Receptionist.class);
        return appointmentRepo.findTodays(searchText);
    }

    /** All of today's appointments that are not cancelled, in time order. */
    public java.util.List<Appointment> getTodaysAppointments() {
        session.currentAs(Receptionist.class);
        java.util.List<Appointment> list = new java.util.ArrayList<>();
        for (Appointment a : appointmentRepo.findByDate(java.time.LocalDate.now())) {
            if (a.getStatus() != nabz.domain.AppointmentStatus.CANCELLED) {
                list.add(a);
            }
        }
        list.sort(java.util.Comparator.comparing(Appointment::getExpectedTime));
        return list;
    }

    public QueueEntry checkInPatient(int appointmentId) {
        session.currentAs(Receptionist.class);
        Appointment appointment = appointmentRepo.findById(appointmentId);
        if (appointment == null) {
            throw new ValidationException("Appointment not found.");
        }
        appointment.validateCheckIn(); // check first, so a failed check in does not use up a token number
        QueueEntry entry = appointment.checkIn(queueManager.nextToken());
        try {
            queueManager.enqueue(entry);
            queueManager.reorder();
            queueRepo.save(entry);
            expectedWait = queueManager.estimateWait(entry);
            appointmentRepo.save(appointment);
        } catch (RuntimeException e) {
            appointment.revertCheckIn();
            queueManager.remove(entry);
            throw e;
        }
        return entry;
    }

    /** Minutes the last checked in patient has to wait. */
    public int getExpectedWait() { return expectedWait; }
}
