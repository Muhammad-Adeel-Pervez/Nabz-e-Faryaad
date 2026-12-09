package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.DispensingRepository;
import nabz.repository.MedicineRepository;
import nabz.repository.PrescriptionRepository;
import nabz.repository.StockMovementRepository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;

/**
 * Pharmacy work: dispensing prescriptions and changing the stock (Pure Fabrication).
 * Rule: a prescription is given completely or not at all, and the stock never goes below zero.
 */
public class PharmacyService {
    public enum LineStatus { OK, OUT_OF_STOCK, NOT_LISTED, SEVERAL_MATCHES }

    /** What would happen to one prescription line. */
    public record LinePlan(int itemNo, PrescriptionItem item, Medicine medicine, int quantity, LineStatus status, String message) {
        public boolean ok() { return status == LineStatus.OK; }
    }

    private final MedicineRepository medicineRepo;
    private final StockMovementRepository movementRepo;
    private final DispensingRepository dispensingRepo;
    private final PrescriptionRepository prescriptionRepo;
    private final Consumer<Runnable> transaction;

    /** transaction = runs a piece of work as one database transaction (everything is saved, or nothing). */
    public PharmacyService(MedicineRepository medicineRepo, StockMovementRepository movementRepo, DispensingRepository dispensingRepo,
                           PrescriptionRepository prescriptionRepo, Consumer<Runnable> transaction) {
        this.medicineRepo = medicineRepo;
        this.movementRepo = movementRepo;
        this.dispensingRepo = dispensingRepo;
        this.prescriptionRepo = prescriptionRepo;
        this.transaction = transaction;
    }

    /** Prescriptions that have medicines and were not given out yet, oldest first. */
    public List<Prescription> findPending() {
        List<Prescription> list = new ArrayList<>();
        for (Prescription p : prescriptionRepo.findAll()) {
            if (!p.getItems().isEmpty() && dispensingRepo.findByPrescription(p) == null) {
                list.add(p);
            }
        }
        list.sort(Comparator.comparing(Prescription::getIssuedAt));
        return list;
    }

    /** Checks every line of the prescription against the stock. Nothing is changed. */
    public List<LinePlan> plan(Prescription prescription) {
        List<LinePlan> plans = new ArrayList<>();
        Map<Integer, Integer> needed = new HashMap<>();
        int no = 1;
        for (PrescriptionItem item : prescription.getItems()) {
            int quantity = item.getTimesPerDay() * item.getDays();
            List<Medicine> matches = medicineRepo.findMatches(item.getMedicineName());
            if (matches.isEmpty()) {
                plans.add(new LinePlan(no++, item, null, quantity, LineStatus.NOT_LISTED,
                        "Not in the pharmacy list. Ask the doctor or add the medicine to the stock list."));
            } else if (matches.size() > 1) {
                plans.add(new LinePlan(no++, item, null, quantity, LineStatus.SEVERAL_MATCHES,
                        "Several medicines match (" + names(matches) + "). The doctor should write the full name."));
            } else {
                Medicine m = matches.get(0);
                int total = needed.merge(m.getMedicineId(), quantity, Integer::sum);
                boolean enough = total <= m.getStock();
                plans.add(new LinePlan(no++, item, m, quantity, enough ? LineStatus.OK : LineStatus.OUT_OF_STOCK,
                        enough ? "In stock (" + m.getStock() + " available)" : "Only " + m.getStock() + " in stock, " + total + " needed."));
            }
        }
        return plans;
    }

    /** Gives all medicines of the prescription: stock goes down, history lines are written, and the record is saved. */
    public Dispensing dispense(Prescription prescription, User pharmacist) {
        if (prescription == null) {
            throw new ValidationException("Please select a prescription.");
        }
        if (pharmacist == null || !pharmacist.canDispense()) {
            throw new ValidationException("Only the pharmacist can give medicines to patients.");
        }
        if (dispensingRepo.findByPrescription(prescription) != null) {
            throw new ValidationException("The medicines of this prescription were already given.");
        }
        List<LinePlan> plans = plan(prescription);
        if (plans.isEmpty()) {
            throw new ValidationException("This prescription has no medicines.");
        }
        for (LinePlan p : plans) {
            if (!p.ok()) {
                throw new ValidationException("Line " + p.itemNo() + " (" + p.item().getMedicineName() + "): " + p.message());
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Dispensing dispensing = new Dispensing(prescription, pharmacist, now);
        Map<Medicine, Integer> oldStock = new LinkedHashMap<>();
        List<StockMovement> newMovements = new ArrayList<>();
        try {
            transaction.accept(() -> {
                for (LinePlan p : plans) {
                    Medicine m = p.medicine();
                    oldStock.putIfAbsent(m, m.getStock());
                    m.removeStock(p.quantity());
                    medicineRepo.save(m);
                    StockMovement move = new StockMovement(IdGenerator.next("movement"), m, -p.quantity(), StockReason.DISPENSED,
                            "Prescription " + prescription.getPrescriptionId(), now, pharmacist);
                    movementRepo.save(move);
                    newMovements.add(move);
                    dispensing.addItem(m, p.quantity(), m.getUnitPrice());
                }
                dispensingRepo.save(dispensing);
            });
        } catch (RuntimeException e) {
            // the database was rolled back, so memory must go back too
            oldStock.forEach(Medicine::restoreStock);
            newMovements.forEach(m -> movementRepo.evict(m.getMovementId()));
            dispensingRepo.evict(prescription.getPrescriptionId());
            throw e;
        }
        return dispensing;
    }

    public Medicine addMedicine(String name, long price, int openingStock, int reorderLevel, User by) {
        Medicine m = new Medicine(IdGenerator.next("medicine"), name, price, openingStock, reorderLevel);
        if (medicineRepo.findByName(m.getName()) != null) {
            throw new ValidationException("The medicine " + m.getName() + " already exists. Use Restock to add stock.");
        }
        transaction.accept(() -> {
            medicineRepo.save(m);
            if (openingStock > 0) {
                movementRepo.save(new StockMovement(IdGenerator.next("movement"), m, openingStock, StockReason.OPENING,
                        "New medicine", LocalDateTime.now(), by));
            }
        });
        return m;
    }

    public void restock(Medicine medicine, int quantity, String note, User by) {
        changeStock(medicine, quantity, StockReason.RESTOCK, note, by);
    }

    /** Takes stock out because of damage or expiry. A reason is required. */
    public void writeOff(Medicine medicine, int quantity, String reason, User by) {
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Please write the reason (for example expired or damaged).");
        }
        changeStock(medicine, -quantity, StockReason.WRITE_OFF, reason, by);
    }

    public void updateMedicine(Medicine medicine, String name, long price, int reorderLevel) {
        if (medicine == null) {
            throw new ValidationException("Please select a medicine.");
        }
        Medicine other = medicineRepo.findByName(name);
        if (other != null && other != medicine) {
            throw new ValidationException("Another medicine already has the name " + name.trim() + ".");
        }
        String oldName = medicine.getName();
        long oldPrice = medicine.getUnitPrice();
        int oldLevel = medicine.getReorderLevel();
        medicine.update(name, price, reorderLevel);
        try {
            medicineRepo.save(medicine);
        } catch (RuntimeException e) {
            medicine.update(oldName, oldPrice, oldLevel);
            throw e;
        }
    }

    public void toggleActive(Medicine medicine) {
        if (medicine == null) {
            throw new ValidationException("Please select a medicine.");
        }
        boolean wasActive = medicine.isActive();
        if (wasActive) medicine.deactivate(); else medicine.activate();
        try {
            medicineRepo.save(medicine);
        } catch (RuntimeException e) {
            if (wasActive) medicine.activate(); else medicine.deactivate();
            throw e;
        }
    }

    private void changeStock(Medicine medicine, int change, StockReason reason, String note, User by) {
        if (medicine == null) {
            throw new ValidationException("Please select a medicine.");
        }
        if (change == 0) {
            throw new ValidationException("Quantity must be at least 1.");
        }
        int old = medicine.getStock();
        try {
            transaction.accept(() -> {
                if (change > 0) medicine.addStock(change); else medicine.removeStock(-change);
                medicineRepo.save(medicine);
                movementRepo.save(new StockMovement(IdGenerator.next("movement"), medicine, change, reason,
                        note == null ? "" : note.trim(), LocalDateTime.now(), by));
            });
        } catch (RuntimeException e) {
            medicine.restoreStock(old);
            throw e;
        }
    }

    private static String names(List<Medicine> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size() && i < 3; i++) {
            sb.append(i == 0 ? "" : ", ").append(list.get(i).getName());
        }
        return list.size() > 3 ? sb + "..." : sb.toString();
    }
}
