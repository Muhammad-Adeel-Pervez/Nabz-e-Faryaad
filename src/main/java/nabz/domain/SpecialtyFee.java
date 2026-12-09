package nabz.domain;

import nabz.exception.ValidationException;

/** The consultation fee of a specialty. */
public class SpecialtyFee {
    private final Specialty specialty;
    private long fee;

    public SpecialtyFee(Specialty specialty, long fee) {
        if (specialty == null) {
            throw new ValidationException("Please choose a specialty.");
        }
        this.specialty = specialty;
        setFee(fee);
    }

    public final void setFee(long fee) {
        if (fee < 0 || fee > 1_000_000) {
            throw new ValidationException("Fee must be a whole number of rupees from 0 to 1,000,000.");
        }
        this.fee = fee;
    }

    public Specialty getSpecialty() { return specialty; }
    public long getFee() { return fee; }
}
