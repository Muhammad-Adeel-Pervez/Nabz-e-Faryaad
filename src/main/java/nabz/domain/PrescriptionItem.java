package nabz.domain;

import nabz.exception.ValidationException;

/** One medicine line of a prescription. */
public class PrescriptionItem {
    private final String medicineName;
    private final String dose;
    private final int timesPerDay;
    private final int days;

    public PrescriptionItem(String medicineName, String dose, int timesPerDay, int days) {
        if (medicineName == null || medicineName.isBlank()) {
            throw new ValidationException("Medicine name is required.");
        }
        if (dose == null || dose.isBlank()) {
            throw new ValidationException("Dose is required.");
        }
        if (timesPerDay < 1 || timesPerDay > 12) {
            throw new ValidationException("Times per day must be from 1 to 12.");
        }
        if (days < 1 || days > 365) {
            throw new ValidationException("Days must be from 1 to 365.");
        }
        this.medicineName = medicineName.trim();
        this.dose = dose.trim();
        this.timesPerDay = timesPerDay;
        this.days = days;
    }

    public String getMedicineName() { return medicineName; }
    public String getDose() { return dose; }
    public int getTimesPerDay() { return timesPerDay; }
    public int getDays() { return days; }
}
