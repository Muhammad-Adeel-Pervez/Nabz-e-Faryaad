package nabz.repository;

import nabz.domain.*;

import java.util.ArrayList;
import java.util.List;

/** Saves which prescriptions were given out and what exactly was given (tables DISPENSING and DISPENSING_ITEM). */
public class DispensingRepository extends BaseRepository<Dispensing> {
    private final PrescriptionRepository prescriptionRepo;
    private final MedicineRepository medicineRepo;
    private final UserRepository userRepo;

    public DispensingRepository(DataSource ds, PrescriptionRepository prescriptionRepo, MedicineRepository medicineRepo,
                                UserRepository userRepo) {
        super(ds);
        this.prescriptionRepo = prescriptionRepo;
        this.medicineRepo = medicineRepo;
        this.userRepo = userRepo;
    }

    @Override protected int idOf(Dispensing d) { return d.getPrescription().getPrescriptionId(); }

    @Override
    protected void persist(Dispensing d) {
        int id = idOf(d);
        upsert("UPDATE DISPENSING SET pharmacist_id = ?, dispensed_at = ? WHERE prescription_id = ?",
                new Object[]{d.getPharmacist().getUserId(), d.getDispensedAt(), id},
                "INSERT INTO DISPENSING (prescription_id, pharmacist_id, dispensed_at) VALUES (?, ?, ?)",
                new Object[]{id, d.getPharmacist().getUserId(), d.getDispensedAt()});
        dataSource.update("DELETE FROM DISPENSING_ITEM WHERE prescription_id = ?", id);
        for (DispensedItem i : d.getItems()) {
            dataSource.update("INSERT INTO DISPENSING_ITEM (prescription_id, item_no, medicine_id, quantity, unit_price) VALUES (?, ?, ?, ?, ?)",
                    id, i.getItemNo(), i.getMedicine().getMedicineId(), i.getQuantity(), i.getUnitPrice());
        }
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM DISPENSING_ITEM WHERE prescription_id = ?", id);
        dataSource.update("DELETE FROM DISPENSING WHERE prescription_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (Dispensing d : dataSource.query("SELECT * FROM DISPENSING ORDER BY prescription_id", rs -> {
            Prescription rx = prescriptionRepo.findById(rs.getInt("prescription_id"));
            User pharmacist = userRepo.findById(rs.getInt("pharmacist_id"));
            return rx == null || pharmacist == null ? null : new Dispensing(rx, pharmacist, DataSource.readDateTime(rs, "dispensed_at"));
        })) {
            if (d != null) {
                records.put(idOf(d), d);
            }
        }
        dataSource.query("SELECT * FROM DISPENSING_ITEM ORDER BY prescription_id, item_no", rs -> {
            Dispensing d = records.get(rs.getInt("prescription_id"));
            Medicine m = medicineRepo.findById(rs.getInt("medicine_id"));
            if (d != null && m != null) {
                d.addItem(m, rs.getInt("quantity"), rs.getLong("unit_price"));
            }
            return 1;
        });
    }

    public Dispensing findByPrescription(Prescription p) {
        return p == null ? null : records.get(p.getPrescriptionId());
    }

    public List<Dispensing> findAllList() { return new ArrayList<>(records.values()); }
}
