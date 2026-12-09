package nabz.repository;

import nabz.domain.Specialty;
import nabz.domain.SpecialtyFee;

/** The consultation fee of each specialty (table SPECIALTY_FEE). */
public class SpecialtyFeeRepository extends BaseRepository<SpecialtyFee> {
    private final SpecialtyRepository specialtyRepo;

    public SpecialtyFeeRepository(DataSource ds, SpecialtyRepository specialtyRepo) {
        super(ds);
        this.specialtyRepo = specialtyRepo;
    }

    @Override protected int idOf(SpecialtyFee f) { return f.getSpecialty().getSpecialtyId(); }

    @Override
    protected void persist(SpecialtyFee f) {
        upsert("UPDATE SPECIALTY_FEE SET fee = ? WHERE specialty_id = ?", new Object[]{f.getFee(), f.getSpecialty().getSpecialtyId()},
                "INSERT INTO SPECIALTY_FEE (specialty_id, fee) VALUES (?, ?)", new Object[]{f.getSpecialty().getSpecialtyId(), f.getFee()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM SPECIALTY_FEE WHERE specialty_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (SpecialtyFee f : dataSource.query("SELECT * FROM SPECIALTY_FEE", rs -> {
            Specialty s = specialtyRepo.findById(rs.getInt("specialty_id"));
            return s == null ? null : new SpecialtyFee(s, rs.getLong("fee"));
        })) {
            if (f != null) {
                records.put(idOf(f), f);
            }
        }
    }

    /** The fee of a specialty, or null if the admin has not set one. */
    public SpecialtyFee findFor(Specialty specialty) {
        return specialty == null ? null : records.get(specialty.getSpecialtyId());
    }
}
