package nabz.repository;

import nabz.domain.Appointment;
import nabz.domain.Consultation;

public class ConsultationRepository extends BaseRepository<Consultation> {
    private final AppointmentRepository appointmentRepo;

    public ConsultationRepository(DataSource ds, AppointmentRepository appointmentRepo) {
        super(ds);
        this.appointmentRepo = appointmentRepo;
    }

    @Override protected int idOf(Consultation c) { return c.getConsultationId(); }

    @Override
    protected void persist(Consultation c) {
        upsert("UPDATE CONSULTATION SET start_time = ?, end_time = ?, findings = ?, diagnosis = ?, notes = ?, follow_up_date = ?, "
                        + "appointment_id = ? WHERE consultation_id = ?",
                new Object[]{c.getStartTime(), c.getEndTime(), c.getFindings(), c.getDiagnosis(), c.getNotes(), c.getFollowUpDate(),
                        c.getAppointment().getAppointmentId(), c.getConsultationId()},
                "INSERT INTO CONSULTATION (consultation_id, start_time, end_time, findings, diagnosis, notes, follow_up_date, "
                        + "appointment_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{c.getConsultationId(), c.getStartTime(), c.getEndTime(), c.getFindings(), c.getDiagnosis(), c.getNotes(),
                        c.getFollowUpDate(), c.getAppointment().getAppointmentId()});
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM CONSULTATION WHERE consultation_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (Consultation c : dataSource.query("SELECT * FROM CONSULTATION ORDER BY consultation_id", rs -> {
            Appointment a = appointmentRepo.findById(rs.getInt("appointment_id"));
            Consultation con = new Consultation(rs.getInt("consultation_id"), DataSource.readDateTime(rs, "start_time"),
                    DataSource.readDateTime(rs, "end_time"), rs.getString("findings"), rs.getString("diagnosis"),
                    rs.getString("notes"), DataSource.readDate(rs, "follow_up_date"), a);
            a.restoreConsultation(con);
            return con;
        })) {
            records.put(c.getConsultationId(), c);
        }
        seedIds("consultation");
    }
}
