package nabz.controller;

import nabz.domain.ClinicAdmin;
import nabz.domain.Specialty;
import nabz.domain.SpecialtyFee;
import nabz.exception.ValidationException;
import nabz.repository.SpecialtyFeeRepository;
import nabz.repository.SpecialtyRepository;
import nabz.service.AuditService;

import java.util.ArrayList;
import java.util.List;

/** The admin sets the consultation fee of every specialty. */
public class FeeController {
    private final SpecialtyRepository specialtyRepo;
    private final SpecialtyFeeRepository feeRepo;
    private final Session session;
    private final AuditService audit;

    public FeeController(SpecialtyRepository specialtyRepo, SpecialtyFeeRepository feeRepo, Session session, AuditService audit) {
        this.audit = audit;
        this.specialtyRepo = specialtyRepo;
        this.feeRepo = feeRepo;
        this.session = session;
    }

    public List<Specialty> openFees() {
        session.currentAs(ClinicAdmin.class);
        return new ArrayList<>(specialtyRepo.findAll());
    }

    /** The fee of a specialty, or -1 if none is set. */
    public long getFee(Specialty specialty) {
        SpecialtyFee f = feeRepo.findFor(specialty);
        return f == null ? -1 : f.getFee();
    }

    public void setFee(Specialty specialty, long fee) {
        session.currentAs(ClinicAdmin.class);
        if (specialty == null) {
            throw new ValidationException("Please select a specialty.");
        }
        SpecialtyFee existing = feeRepo.findFor(specialty);
        if (existing == null) {
            feeRepo.save(new SpecialtyFee(specialty, fee));
            audit.record(session.getUser(), "FEE_SET", specialty.getName() + " Rs " + fee);
            return;
        }
        long old = existing.getFee();
        existing.setFee(fee);
        try {
            feeRepo.save(existing);
        } catch (RuntimeException e) {
            existing.setFee(old);
            throw e;
        }
        audit.record(session.getUser(), "FEE_SET", specialty.getName() + " Rs " + old + " -> Rs " + fee);
    }
}
