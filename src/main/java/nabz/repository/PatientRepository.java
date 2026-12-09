package nabz.repository;

import nabz.domain.Patient;

public class PatientRepository extends BaseRepository<Patient> {
    public PatientRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Patient p) { return p.getPatientId(); }

    @Override
    protected void persist(Patient p) {
        upsert("UPDATE PATIENT SET full_name = ?, age = ?, gender = ?, phone = ?, address = ? WHERE patient_id = ?",
                new Object[]{p.getName(), p.getAge(), p.getGender(), p.getPhone(), p.getAddress(), p.getPatientId()},
                "INSERT INTO PATIENT (patient_id, full_name, age, gender, phone, address) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{p.getPatientId(), p.getName(), p.getAge(), p.getGender(), p.getPhone(), p.getAddress()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM PATIENT WHERE patient_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Patient p : dataSource.query("SELECT * FROM PATIENT ORDER BY patient_id", rs -> new Patient(
                rs.getInt("patient_id"), rs.getString("full_name"), rs.getInt("age"), rs.getString("gender"),
                rs.getString("phone"), rs.getString("address")))) {
            records.put(p.getPatientId(), p);
        }
        seedIds("patient");
    }

    /** Finds a patient by id, phone number or part of the name. Returns null if nobody matches. */
    public Patient search(String searchText) {
        if (searchText == null || searchText.isBlank()) {
            return null;
        }
        String s = searchText.trim().toLowerCase();
        for (Patient p : records.values()) {
            if (String.valueOf(p.getPatientId()).equals(s)) return p;
        }
        for (Patient p : records.values()) {
            if (p.getPhone().replace("-", "").contains(s.replace("-", "")) || p.getName().toLowerCase().contains(s)) return p;
        }
        return null;
    }
}
