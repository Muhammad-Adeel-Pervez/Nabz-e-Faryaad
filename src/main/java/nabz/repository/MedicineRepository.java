package nabz.repository;

import nabz.domain.Medicine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Saves the medicines of the pharmacy (table MEDICINE). */
public class MedicineRepository extends BaseRepository<Medicine> {
    public MedicineRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Medicine m) { return m.getMedicineId(); }

    @Override
    protected void persist(Medicine m) {
        upsert("UPDATE MEDICINE SET medicine_name = ?, unit_price = ?, stock_qty = ?, reorder_level = ?, is_active = ? WHERE medicine_id = ?",
                new Object[]{m.getName(), m.getUnitPrice(), m.getStock(), m.getReorderLevel(), m.isActive(), m.getMedicineId()},
                "INSERT INTO MEDICINE (medicine_id, medicine_name, unit_price, stock_qty, reorder_level, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{m.getMedicineId(), m.getName(), m.getUnitPrice(), m.getStock(), m.getReorderLevel(), m.isActive()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM MEDICINE WHERE medicine_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Medicine m : dataSource.query("SELECT * FROM MEDICINE ORDER BY medicine_id", rs -> {
            Medicine med = new Medicine(rs.getInt("medicine_id"), rs.getString("medicine_name"), rs.getLong("unit_price"),
                    rs.getInt("stock_qty"), rs.getInt("reorder_level"));
            if (!DataSource.readBool(rs, "is_active")) {
                med.deactivate();
            }
            return med;
        })) {
            records.put(m.getMedicineId(), m);
        }
        seedIds("medicine");
    }

    /** All medicines, sorted by name. */
    public List<Medicine> findAllSorted() {
        List<Medicine> list = findAll();
        list.sort(Comparator.comparing(m -> m.getName().toLowerCase()));
        return list;
    }

    public Medicine findByName(String name) {
        if (name == null) return null;
        return records.values().stream().filter(m -> m.getName().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
    }

    /** Active medicines whose name is the given text, or starts with it. The exact name comes first alone. */
    public List<Medicine> findMatches(String typedName) {
        List<Medicine> found = new ArrayList<>();
        if (typedName == null || typedName.isBlank()) {
            return found;
        }
        String typed = typedName.trim().toLowerCase();
        for (Medicine m : records.values()) {
            if (m.isActive() && m.getName().equalsIgnoreCase(typed)) {
                found.add(m);
                return found;
            }
        }
        for (Medicine m : records.values()) {
            if (m.isActive() && m.getName().toLowerCase().startsWith(typed)) {
                found.add(m);
            }
        }
        return found;
    }
}
