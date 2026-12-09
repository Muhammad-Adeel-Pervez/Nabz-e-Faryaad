package nabz.app;

import nabz.domain.Specialty;
import nabz.domain.SpecialtyFee;
import nabz.domain.User;
import nabz.repository.MedicineRepository;
import nabz.repository.SpecialtyFeeRepository;
import nabz.repository.SpecialtyRepository;
import nabz.repository.UserRepository;
import nabz.service.PharmacyService;

import java.util.Map;

/** Gives a new or older database a first medicine list and consultation fees, so billing and pharmacy work right away. */
final class PharmacySeeder {
    private PharmacySeeder() {
    }

    static void seedFees(SpecialtyRepository specialtyRepo, SpecialtyFeeRepository feeRepo) {
        Map<String, Long> known = Map.of("General Medicine", 1500L, "Pediatrics", 1800L, "Cardiology", 3000L,
                "Dermatology", 2000L, "ENT", 2000L);
        for (Specialty s : specialtyRepo.findAll()) {
            if (feeRepo.findFor(s) == null) {
                feeRepo.save(new SpecialtyFee(s, known.getOrDefault(s.getName(), 1500L)));
            }
        }
    }

    static void seedMedicines(MedicineRepository medicineRepo, PharmacyService service, UserRepository userRepo) {
        if (!medicineRepo.findAll().isEmpty()) {
            return;
        }
        User by = userRepo.findByUsername("pharmacy");
        if (by == null) {
            by = userRepo.findByUsername("admin");
        }
        if (by == null) {
            return;
        }
        // name, price per tablet/capsule/unit (rupees), opening stock, reorder level
        Object[][] list = {
                {"Paracetamol 500mg", 3L, 600, 150}, {"Ibuprofen 400mg", 5L, 400, 100}, {"Amoxicillin 500mg", 18L, 300, 90},
                {"Azithromycin 500mg", 60L, 120, 40}, {"Cetirizine 10mg", 6L, 300, 80}, {"Loratadine 10mg", 8L, 200, 60},
                {"Omeprazole 20mg", 12L, 350, 100}, {"Metformin 500mg", 4L, 500, 150}, {"Amlodipine 5mg", 7L, 300, 80},
                {"Salbutamol Syrup 100ml", 220L, 30, 10}, {"ORS Sachet", 25L, 150, 50}, {"Cough Syrup 120ml", 180L, 25, 10},
                {"Vitamin D3 Capsule", 35L, 90, 30}, {"Hydrocortisone Cream 15g", 160L, 8, 10}, {"Diclofenac 50mg", 9L, 40, 60}};
        for (Object[] m : list) {
            try {
                service.addMedicine((String) m[0], (Long) m[1], (Integer) m[2], (Integer) m[3], by);
            } catch (RuntimeException e) {
                System.err.println("Could not add demo medicine " + m[0] + ": " + e.getMessage());
            }
        }
    }
}
