package nabz.repository;

import nabz.domain.Medicine;
import nabz.domain.StockMovement;
import nabz.domain.StockReason;
import nabz.domain.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The stock history (table STOCK_MOVEMENT). Rows are only added, never changed. */
public class StockMovementRepository extends BaseRepository<StockMovement> {
    private final MedicineRepository medicineRepo;
    private final UserRepository userRepo;

    public StockMovementRepository(DataSource ds, MedicineRepository medicineRepo, UserRepository userRepo) {
        super(ds);
        this.medicineRepo = medicineRepo;
        this.userRepo = userRepo;
    }

    @Override protected int idOf(StockMovement m) { return m.getMovementId(); }

    @Override
    protected void persist(StockMovement m) {
        // a history line is only ever added, so there is no update
        dataSource.update("INSERT INTO STOCK_MOVEMENT (movement_id, medicine_id, qty_change, reason, note, moved_at, user_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                m.getMovementId(), m.getMedicine().getMedicineId(), m.getQuantityChange(), m.getReason(), m.getNote(),
                m.getMovedAt(), m.getUser().getUserId());
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM STOCK_MOVEMENT WHERE movement_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (StockMovement m : dataSource.query("SELECT * FROM STOCK_MOVEMENT ORDER BY movement_id", rs -> {
            Medicine med = medicineRepo.findById(rs.getInt("medicine_id"));
            User user = userRepo.findById(rs.getInt("user_id"));
            if (med == null || user == null) {
                return null;
            }
            return new StockMovement(rs.getInt("movement_id"), med, rs.getInt("qty_change"),
                    StockReason.valueOf(rs.getString("reason")), rs.getString("note"),
                    DataSource.readDateTime(rs, "moved_at"), user);
        })) {
            if (m != null) {
                records.put(m.getMovementId(), m);
            }
        }
        seedIds("movement");
    }

    /** History of one medicine, newest first. */
    public List<StockMovement> findByMedicine(int medicineId) {
        List<StockMovement> list = new ArrayList<>();
        for (StockMovement m : records.values()) {
            if (m.getMedicine().getMedicineId() == medicineId) {
                list.add(m);
            }
        }
        list.sort(Comparator.comparing(StockMovement::getMovedAt).thenComparing(StockMovement::getMovementId).reversed());
        return list;
    }
}
