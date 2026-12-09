package nabz.controller;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.MedicineRepository;
import nabz.repository.StockMovementRepository;
import nabz.service.AuditService;
import nabz.service.PharmacyService;

import java.util.List;

/**
 * Pharmacy: medicine stock and giving medicines to patients.
 * The pharmacist and the admin manage the stock; only the pharmacist dispenses; only the admin changes prices.
 */
public class PharmacyController {
    private final MedicineRepository medicineRepo;
    private final StockMovementRepository movementRepo;
    private final PharmacyService service;
    private final Session session;
    private final AuditService audit;

    public PharmacyController(MedicineRepository medicineRepo, StockMovementRepository movementRepo, PharmacyService service,
                              Session session, AuditService audit) {
        this.audit = audit;
        this.medicineRepo = medicineRepo;
        this.movementRepo = movementRepo;
        this.service = service;
        this.session = session;
    }

    // ---------- stock (pharmacist and admin) ----------

    public List<Medicine> openStock() {
        stockUser();
        return medicineRepo.findAllSorted();
    }

    public List<StockMovement> getHistory(Medicine medicine) {
        stockUser();
        return medicine == null ? List.of() : movementRepo.findByMedicine(medicine.getMedicineId());
    }

    /** Only the admin may change prices and names. The screen uses this to show or hide the button. */
    public boolean canEditPrices() {
        return session.getUser() instanceof ClinicAdmin;
    }

    public Medicine addMedicine(String name, long price, int openingStock, int reorderLevel) {
        User by = stockUser();
        Medicine m = service.addMedicine(name, price, openingStock, reorderLevel, by);
        audit.record(by, "MEDICINE_ADDED", m.getName() + ", stock " + openingStock + ", " + Money.format(price));
        return m;
    }

    public void restock(Medicine medicine, int quantity, String note) {
        User by = stockUser();
        service.restock(medicine, quantity, note, by);
        audit.record(by, "STOCK_ADDED", medicine.getName() + " +" + quantity);
    }

    public void writeOff(Medicine medicine, int quantity, String reason) {
        User by = stockUser();
        service.writeOff(medicine, quantity, reason, by);
        audit.record(by, "STOCK_WRITTEN_OFF", medicine.getName() + " -" + quantity + " (" + reason + ")");
    }

    public void editMedicine(Medicine medicine, String name, long price, int reorderLevel) {
        stockUser();
        session.currentAs(ClinicAdmin.class);
        service.updateMedicine(medicine, name, price, reorderLevel);
        audit.record(session.getUser(), "MEDICINE_EDITED", medicine.getName() + ", " + Money.format(price));
    }

    public void toggleActive(Medicine medicine) {
        stockUser();
        session.currentAs(ClinicAdmin.class);
        service.toggleActive(medicine);
        audit.record(session.getUser(), "MEDICINE_SWITCHED", medicine.getName() + (medicine.isActive() ? " on" : " off"));
    }

    // ---------- dispensing (pharmacist) ----------

    public List<Prescription> openDispensing() {
        pharmacist();
        return service.findPending();
    }

    public List<PharmacyService.LinePlan> preview(Prescription prescription) {
        pharmacist();
        if (prescription == null) {
            throw new ValidationException("Please select a prescription.");
        }
        return service.plan(prescription);
    }

    public Dispensing dispense(Prescription prescription) {
        User by = pharmacist();
        Dispensing d = service.dispense(prescription, by);
        audit.record(by, "MEDICINES_GIVEN", "prescription " + prescription.getPrescriptionId() + ", " + Money.format(d.getTotal()));
        return d;
    }

    // ---------- checks ----------

    private User stockUser() {
        User u = session.getUser();
        if (u == null || !u.canManageStock()) {
            throw new ValidationException("You are not allowed to do this action.");
        }
        return u;
    }

    private User pharmacist() {
        User u = session.getUser();
        if (u == null || !u.canDispense()) {
            throw new ValidationException("You are not allowed to do this action.");
        }
        return u;
    }
}
