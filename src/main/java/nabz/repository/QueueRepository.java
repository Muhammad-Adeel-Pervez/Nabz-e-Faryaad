package nabz.repository;

import nabz.domain.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Saves queue entries together with the parts they own: assessments, symptom entries and the override. */
public class QueueRepository extends BaseRepository<QueueEntry> {
    private final AppointmentRepository appointmentRepo;
    private final UserRepository userRepo;
    private final SymptomRepository symptomRepo;

    public QueueRepository(DataSource ds, AppointmentRepository appointmentRepo, UserRepository userRepo,
                           SymptomRepository symptomRepo) {
        super(ds);
        this.appointmentRepo = appointmentRepo;
        this.userRepo = userRepo;
        this.symptomRepo = symptomRepo;
    }

    @Override protected int idOf(QueueEntry q) { return q.getQueueEntryId(); }

    @Override
    protected void persist(QueueEntry q) {
        upsert("UPDATE QUEUE_ENTRY SET token_no = ?, arrival_time = ?, called_at = ?, priority_score = ?, queue_position = ?, "
                        + "queue_status = ?, appointment_id = ? WHERE queue_entry_id = ?",
                new Object[]{q.getTokenNo(), q.getArrivalTime(), q.getCalledAt(), q.getPriorityScore(), q.getQueuePosition(),
                        q.getStatus(), q.getAppointment().getAppointmentId(), q.getQueueEntryId()},
                "INSERT INTO QUEUE_ENTRY (queue_entry_id, token_no, arrival_time, called_at, priority_score, queue_position, "
                        + "queue_status, appointment_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{q.getQueueEntryId(), q.getTokenNo(), q.getArrivalTime(), q.getCalledAt(), q.getPriorityScore(),
                        q.getQueuePosition(), q.getStatus(), q.getAppointment().getAppointmentId()});
        for (SymptomAssessment a : q.getAssessments()) {
            persistAssessment(q, a);
        }
        EmergencyOverride o = q.getOverride();
        if (o != null) {
            upsert("UPDATE EMERGENCY_OVERRIDE SET reason = ?, override_time = ?, queue_entry_id = ?, receptionist_id = ? "
                            + "WHERE override_id = ?",
                    new Object[]{o.getReason(), o.getOverrideTime(), q.getQueueEntryId(), o.getPerformedBy().getUserId(), o.getOverrideId()},
                    "INSERT INTO EMERGENCY_OVERRIDE (override_id, reason, override_time, queue_entry_id, receptionist_id) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    new Object[]{o.getOverrideId(), o.getReason(), o.getOverrideTime(), q.getQueueEntryId(), o.getPerformedBy().getUserId()});
        }
    }

    private void persistAssessment(QueueEntry q, SymptomAssessment a) {
        upsert("UPDATE SYMPTOM_ASSESSMENT SET assessed_at = ?, temperature = ?, blood_pressure = ?, pulse = ?, priority_score = ?, "
                        + "priority_level = ?, has_repeat = ?, note = ?, queue_entry_id = ?, nurse_id = ? WHERE assessment_id = ?",
                new Object[]{a.getAssessedAt(), a.getTemperature(), a.getBloodPressure(), a.getPulse(), a.getPriorityScore(),
                        a.getPriorityLevel(), a.isRepeatSymptom(), a.getNote(), q.getQueueEntryId(), a.getNurse().getUserId(), a.getAssessmentId()},
                "INSERT INTO SYMPTOM_ASSESSMENT (assessment_id, assessed_at, temperature, blood_pressure, pulse, priority_score, "
                        + "priority_level, has_repeat, note, queue_entry_id, nurse_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{a.getAssessmentId(), a.getAssessedAt(), a.getTemperature(), a.getBloodPressure(), a.getPulse(),
                        a.getPriorityScore(), a.getPriorityLevel(), a.isRepeatSymptom(), a.getNote(), q.getQueueEntryId(),
                        a.getNurse().getUserId()});
        dataSource.update("DELETE FROM ASSESSMENT_SYMPTOM WHERE assessment_id = ?", a.getAssessmentId());
        for (SymptomEntry e : a.getSymptomEntries()) {
            dataSource.update("INSERT INTO ASSESSMENT_SYMPTOM (assessment_id, symptom_id, severity) VALUES (?, ?, ?)",
                    a.getAssessmentId(), e.getSymptom().getSymptomId(), e.getSeverity());
        }
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM ASSESSMENT_SYMPTOM WHERE assessment_id IN "
                + "(SELECT assessment_id FROM SYMPTOM_ASSESSMENT WHERE queue_entry_id = ?)", id);
        dataSource.update("DELETE FROM SYMPTOM_ASSESSMENT WHERE queue_entry_id = ?", id);
        dataSource.update("DELETE FROM EMERGENCY_OVERRIDE WHERE queue_entry_id = ?", id);
        dataSource.update("DELETE FROM QUEUE_ENTRY WHERE queue_entry_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (QueueEntry q : dataSource.query("SELECT * FROM QUEUE_ENTRY ORDER BY queue_entry_id", rs -> {
            Appointment appt = appointmentRepo.findById(rs.getInt("appointment_id"));
            QueueEntry entry = new QueueEntry(rs.getInt("queue_entry_id"), rs.getInt("token_no"),
                    DataSource.readDateTime(rs, "arrival_time"), appt);
            entry.restoreState(DataSource.readDateTime(rs, "called_at"), rs.getInt("priority_score"),
                    rs.getInt("queue_position"), QueueStatus.valueOf(rs.getString("queue_status")));
            appt.restoreQueueEntry(entry);
            return entry;
        })) {
            records.put(q.getQueueEntryId(), q);
        }
        java.util.Map<Integer, SymptomAssessment> byId = new java.util.HashMap<>();
        dataSource.query("SELECT * FROM SYMPTOM_ASSESSMENT ORDER BY assessment_id", rs -> {
            SymptomAssessment a = new SymptomAssessment(rs.getInt("assessment_id"), (TriageNurse) userRepo.findById(rs.getInt("nurse_id")));
            String level = rs.getString("priority_level");
            Double temp = rs.getBigDecimal("temperature") == null ? null : rs.getBigDecimal("temperature").doubleValue();
            a.restoreState(DataSource.readDateTime(rs, "assessed_at"), temp, rs.getString("blood_pressure"),
                    DataSource.readInt(rs, "pulse"), rs.getInt("priority_score"), level == null ? null : PriorityLevel.valueOf(level),
                    DataSource.readBool(rs, "has_repeat"), rs.getString("note"));
            byId.put(a.getAssessmentId(), a);
            records.get(rs.getInt("queue_entry_id")).restoreAssessment(a);
            return 1;
        });
        dataSource.query("SELECT * FROM ASSESSMENT_SYMPTOM", rs -> {
            byId.get(rs.getInt("assessment_id")).restoreEntry(
                    new SymptomEntry(symptomRepo.findById(rs.getInt("symptom_id")), rs.getInt("severity")));
            return 1;
        });
        dataSource.query("SELECT * FROM EMERGENCY_OVERRIDE", rs -> {
            records.get(rs.getInt("queue_entry_id")).restoreOverride(new EmergencyOverride(rs.getInt("override_id"),
                    rs.getString("reason"), DataSource.readDateTime(rs, "override_time"),
                    (Receptionist) userRepo.findById(rs.getInt("receptionist_id"))));
            return 1;
        });
        seedIds("queue");
        IdGenerator.seed("assessment", byId.keySet().stream().mapToInt(i -> i).max().orElse(0));
        IdGenerator.seed("override", records.values().stream().filter(QueueEntry::hasOverride)
                .mapToInt(q -> q.getOverride().getOverrideId()).max().orElse(0));
    }

    public List<QueueEntry> findWaiting() {
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : records.values()) {
            if (q.isWaiting()) list.add(q);
        }
        return list;
    }

    public List<QueueEntry> findWaitingByDoctor(int doctorId) {
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : findWaiting()) {
            if (q.getDoctor().getUserId() == doctorId) list.add(q);
        }
        return list;
    }

    /** All entries that arrived between two dates. doctorId 0 means all doctors. */
    public List<QueueEntry> findBetween(LocalDate from, LocalDate to, int doctorId) {
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : records.values()) {
            LocalDate d = q.getArrivalTime().toLocalDate();
            boolean inRange = !d.isBefore(from) && !d.isAfter(to);
            if (inRange && (doctorId == 0 || q.getDoctor().getUserId() == doctorId)) list.add(q);
        }
        return list;
    }
}
