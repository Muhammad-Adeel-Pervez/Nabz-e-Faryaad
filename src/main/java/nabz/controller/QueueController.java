package nabz.controller;

import nabz.domain.Doctor;
import nabz.domain.QueueEntry;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.QueueRepository;
import nabz.service.QueueManager;

import java.util.List;

/** UC-7 Call Next Patient. */
public class QueueController {
    private final QueueManager queueManager;
    private final QueueRepository queueRepo;
    private final AppointmentRepository appointmentRepo;
    private final Session session;
    private int doctorId;

    public QueueController(QueueManager queueManager, QueueRepository queueRepo,
                           AppointmentRepository appointmentRepo, Session session) {
        this.queueManager = queueManager;
        this.queueRepo = queueRepo;
        this.appointmentRepo = appointmentRepo;
        this.session = session;
    }

    public List<QueueEntry> viewQueue(int doctorId) {
        session.currentAs(Doctor.class);
        this.doctorId = doctorId;
        return queueManager.getWaitingListFor(doctorId);
    }

    public QueueEntry callNextPatient() {
        Doctor doctor = session.currentAs(Doctor.class);
        if (doctor.isBusy()) {
            throw new ValidationException("Please finish the current consultation first.");
        }
        QueueEntry entry = queueManager.nextFor(doctor.getUserId());
        if (entry == null) {
            throw new ValidationException("No patients are waiting.");
        }
        entry.markCalled();
        try {
            queueRepo.save(entry);
            appointmentRepo.save(entry.getAppointment());
        } catch (RuntimeException e) {
            entry.revertCall();
            throw e;
        }
        queueManager.reorder();
        return entry;
    }
}
