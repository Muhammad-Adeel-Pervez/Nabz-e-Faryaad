package nabz.repository;

import nabz.domain.Consultation;
import nabz.domain.Patient;
import nabz.domain.Prescription;
import nabz.domain.PrescriptionItem;

import java.util.ArrayList;
import java.util.List;

public class PrescriptionRepository extends BaseRepository<Prescription> {
    private final ConsultationRepository consultationRepo;

    public PrescriptionRepository(DataSource ds, ConsultationRepository consultationRepo) {
        super(ds);
        this.consultationRepo = consultationRepo;
    }

    @Override protected int idOf(Prescription p) { return p.getPrescriptionId(); }

    @Override
    protected void persist(Prescription p) {
        upsert("UPDATE PRESCRIPTION SET issued_at = ?, instructions = ?, consultation_id = ? WHERE prescription_id = ?",
                new Object[]{p.getIssuedAt(), p.getInstructions(), p.getConsultation().getConsultationId(), p.getPrescriptionId()},
                "INSERT INTO PRESCRIPTION (prescription_id, issued_at, instructions, consultation_id) VALUES (?, ?, ?, ?)",
                new Object[]{p.getPrescriptionId(), p.getIssuedAt(), p.getInstructions(), p.getConsultation().getConsultationId()});
        dataSource.update("DELETE FROM PRESCRIPTION_ITEM WHERE prescription_id = ?", p.getPrescriptionId());
        int no = 1;
        for (PrescriptionItem i : p.getItems()) {
            dataSource.update("INSERT INTO PRESCRIPTION_ITEM (prescription_id, item_no, medicine_name, dose, times_per_day, days) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", p.getPrescriptionId(), no++, i.getMedicineName(), i.getDose(),
                    i.getTimesPerDay(), i.getDays());
        }
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM PRESCRIPTION_ITEM WHERE prescription_id = ?", id);
        dataSource.update("DELETE FROM PRESCRIPTION WHERE prescription_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (Prescription p : dataSource.query("SELECT * FROM PRESCRIPTION ORDER BY prescription_id", rs -> {
            Consultation c = consultationRepo.findById(rs.getInt("consultation_id"));
            Prescription rx = c.createPrescriptionWithId(rs.getInt("prescription_id"), DataSource.readDateTime(rs, "issued_at"));
            rx.setInstructions(rs.getString("instructions"));
            return rx;
        })) {
            records.put(p.getPrescriptionId(), p);
        }
        dataSource.query("SELECT * FROM PRESCRIPTION_ITEM ORDER BY prescription_id, item_no", rs -> {
            records.get(rs.getInt("prescription_id")).addItem(rs.getString("medicine_name"), rs.getString("dose"),
                    rs.getInt("times_per_day"), rs.getInt("days"));
            return 1;
        });
        seedIds("prescription");
    }

    public List<Prescription> findByPatient(Patient patient) {
        List<Prescription> list = new ArrayList<>();
        for (Prescription p : records.values()) {
            if (p.getConsultation().getPatient() == patient) list.add(p);
        }
        return list;
    }
}
