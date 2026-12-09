package nabz.repository;

import nabz.domain.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AppointmentRepository extends BaseRepository<Appointment> {
    private final PatientRepository patientRepo;
    private final UserRepository userRepo;

    public AppointmentRepository(DataSource ds, PatientRepository patientRepo, UserRepository userRepo) {
        super(ds);
        this.patientRepo = patientRepo;
        this.userRepo = userRepo;
    }

    @Override protected int idOf(Appointment a) { return a.getAppointmentId(); }

    @Override
    protected void persist(Appointment a) {
        upsert("UPDATE APPOINTMENT SET appt_date = ?, scheduled_time = ?, expected_time = ?, appt_status = ?, is_walk_in = ?, "
                        + "patient_id = ?, doctor_id = ?, booked_by = ? WHERE appointment_id = ?",
                new Object[]{a.getDate(), a.getScheduledTime(), a.getExpectedTime(), a.getStatus(), a.isWalkIn(),
                        a.getPatient().getPatientId(), a.getDoctor().getUserId(), a.getBookedBy().getUserId(), a.getAppointmentId()},
                "INSERT INTO APPOINTMENT (appointment_id, appt_date, scheduled_time, expected_time, appt_status, is_walk_in, "
                        + "patient_id, doctor_id, booked_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{a.getAppointmentId(), a.getDate(), a.getScheduledTime(), a.getExpectedTime(), a.getStatus(),
                        a.isWalkIn(), a.getPatient().getPatientId(), a.getDoctor().getUserId(), a.getBookedBy().getUserId()});
        // the history belongs to the appointment, so it is written again with it
        dataSource.update("DELETE FROM RESCHEDULE_RECORD WHERE appointment_id = ?", a.getAppointmentId());
        int seq = 1;
        for (RescheduleRecord r : a.getHistory()) {
            dataSource.update("INSERT INTO RESCHEDULE_RECORD (appointment_id, seq_no, old_time, new_time, changed_at, reason) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", a.getAppointmentId(), seq++, r.getOldTime(), r.getNewTime(),
                    r.getChangedAt(), r.getReason());
        }
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM RESCHEDULE_RECORD WHERE appointment_id = ?", id);
        dataSource.update("DELETE FROM APPOINTMENT WHERE appointment_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (Appointment a : dataSource.query("SELECT * FROM APPOINTMENT ORDER BY appointment_id", rs -> {
            Patient patient = patientRepo.findById(rs.getInt("patient_id"));
            Doctor doctor = (Doctor) userRepo.findById(rs.getInt("doctor_id"));
            Receptionist bookedBy = (Receptionist) userRepo.findById(rs.getInt("booked_by"));
            Appointment ap = new Appointment(rs.getInt("appointment_id"), DataSource.readDate(rs, "appt_date"),
                    DataSource.readTime(rs, "scheduled_time"), patient, doctor, bookedBy);
            ap.restoreState(DataSource.readTime(rs, "expected_time"),
                    AppointmentStatus.valueOf(rs.getString("appt_status")), DataSource.readBool(rs, "is_walk_in"));
            return ap;
        })) {
            records.put(a.getAppointmentId(), a);
            a.getPatient().addAppointment(a);
            a.getDoctor().addAppointment(a);
        }
        dataSource.query("SELECT * FROM RESCHEDULE_RECORD ORDER BY appointment_id, seq_no", rs -> {
            records.get(rs.getInt("appointment_id")).restoreHistory(new RescheduleRecord(
                    DataSource.readTime(rs, "old_time"), DataSource.readTime(rs, "new_time"),
                    DataSource.readDateTime(rs, "changed_at"), rs.getString("reason")));
            return 1;
        });
        seedIds("appointment");
    }

    /** Today's open appointment that matches an appointment number, a patient name or a phone number. */
    public Appointment findTodays(String searchText) {
        if (searchText == null || searchText.isBlank()) {
            return null;
        }
        String s = searchText.trim().toLowerCase();
        LocalDate today = LocalDate.now();
        List<Appointment> open = new ArrayList<>();
        for (Appointment a : records.values()) {
            if (a.getDate().equals(today) && a.getStatus() != AppointmentStatus.CANCELLED
                    && a.getStatus() != AppointmentStatus.COMPLETED) {
                open.add(a);
            }
        }
        for (Appointment a : open) {
            if (String.valueOf(a.getAppointmentId()).equals(s)) return a;
        }
        for (Appointment a : open) {
            if (a.getPatient().getName().toLowerCase().contains(s)
                    || a.getPatient().getPhone().replace("-", "").contains(s.replace("-", ""))) return a;
        }
        return null;
    }

    public List<Appointment> findByDate(LocalDate date) {
        List<Appointment> list = new ArrayList<>();
        for (Appointment a : records.values()) {
            if (a.getDate().equals(date)) list.add(a);
        }
        return list;
    }
}
