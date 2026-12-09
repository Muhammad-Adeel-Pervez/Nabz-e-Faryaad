package nabz.repository;

import nabz.domain.Symptom;

import java.util.List;

public class SymptomRepository extends BaseRepository<Symptom> {
    public SymptomRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Symptom s) { return s.getSymptomId(); }

    @Override
    protected void persist(Symptom s) {
        upsert("UPDATE SYMPTOM SET symptom_name = ?, points = ? WHERE symptom_id = ?", new Object[]{s.getName(), s.getPoints(), s.getSymptomId()},
                "INSERT INTO SYMPTOM (symptom_id, symptom_name, points) VALUES (?, ?, ?)", new Object[]{s.getSymptomId(), s.getName(), s.getPoints()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM SYMPTOM WHERE symptom_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Symptom s : dataSource.query("SELECT * FROM SYMPTOM ORDER BY symptom_name",
                rs -> new Symptom(rs.getInt("symptom_id"), rs.getString("symptom_name"), rs.getInt("points")))) {
            records.put(s.getSymptomId(), s);
        }
        seedIds("symptom");
    }

    /** Saves many symptoms in one transaction. */
    public void saveAll(List<Symptom> symptoms) {
        dataSource.transaction(() -> {
            for (Symptom s : symptoms) {
                persist(s);
                records.put(s.getSymptomId(), s);
            }
        });
    }

    public Symptom findByName(String name) {
        return records.values().stream().filter(s -> s.getName().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
    }
}
