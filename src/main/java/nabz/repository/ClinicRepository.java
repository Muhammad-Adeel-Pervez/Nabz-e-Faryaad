package nabz.repository;

import nabz.domain.Clinic;

import java.time.LocalTime;

public class ClinicRepository extends BaseRepository<Clinic> {
    public ClinicRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Clinic c) { return c.getClinicId(); }

    @Override
    protected void persist(Clinic c) {
        upsert("UPDATE CLINIC SET clinic_name = ?, address = ?, open_time = ?, close_time = ? WHERE clinic_id = ?",
                new Object[]{c.getClinicName(), c.getAddress(), c.getOpenTime(), c.getCloseTime(), c.getClinicId()},
                "INSERT INTO CLINIC (clinic_id, clinic_name, address, open_time, close_time) VALUES (?, ?, ?, ?, ?)",
                new Object[]{c.getClinicId(), c.getClinicName(), c.getAddress(), c.getOpenTime(), c.getCloseTime()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM CLINIC WHERE clinic_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Clinic c : dataSource.query("SELECT * FROM CLINIC ORDER BY clinic_id", rs -> new Clinic(rs.getInt("clinic_id"),
                rs.getString("clinic_name"), rs.getString("address"),
                LocalTime.parse(rs.getString("open_time")), LocalTime.parse(rs.getString("close_time"))))) {
            records.put(c.getClinicId(), c);
        }
        seedIds("clinic");
    }

    /** The system has one clinic. */
    public Clinic getClinic() { return records.values().stream().findFirst().orElse(null); }
}
