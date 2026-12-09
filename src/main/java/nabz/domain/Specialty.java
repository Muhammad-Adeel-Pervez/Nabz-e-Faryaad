package nabz.domain;

import nabz.exception.ValidationException;

public class Specialty {
    private final int specialtyId;
    private String name;

    public Specialty(int specialtyId, String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Specialty name is required.");
        }
        this.specialtyId = specialtyId;
        this.name = name.trim();
    }

    public int getSpecialtyId() { return specialtyId; }
    public String getName() { return name; }

    @Override
    public String toString() { return name; }
}
