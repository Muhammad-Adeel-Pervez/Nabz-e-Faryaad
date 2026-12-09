package nabz.repository;

import nabz.domain.Specialty;

public class SpecialtyRepository extends BaseRepository<Specialty> {
    public SpecialtyRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Specialty s) { return s.getSpecialtyId(); }

    @Override
    protected void persist(Specialty s) {
        upsert("UPDATE SPECIALTY SET specialty_name = ? WHERE specialty_id = ?", new Object[]{s.getName(), s.getSpecialtyId()},
                "INSERT INTO SPECIALTY (specialty_id, specialty_name) VALUES (?, ?)", new Object[]{s.getSpecialtyId(), s.getName()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM SPECIALTY WHERE specialty_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Specialty s : dataSource.query("SELECT specialty_id, specialty_name FROM SPECIALTY ORDER BY specialty_id",
                rs -> new Specialty(rs.getInt("specialty_id"), rs.getString("specialty_name")))) {
            records.put(s.getSpecialtyId(), s);
        }
        seedIds("specialty");
    }

    public Specialty findByName(String name) {
        if (name == null) return null;
        return records.values().stream().filter(s -> s.getName().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
    }
}
