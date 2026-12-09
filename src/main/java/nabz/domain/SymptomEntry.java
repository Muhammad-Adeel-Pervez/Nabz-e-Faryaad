package nabz.domain;

import nabz.exception.ValidationException;

/** One symptom of one assessment, with how severe it is (1 to 5). */
public class SymptomEntry {
    public static final int MIN_SEVERITY = 1;
    public static final int MAX_SEVERITY = 5;

    private final Symptom symptom;
    private int severity;

    public SymptomEntry(Symptom symptom, int severity) {
        if (symptom == null) {
            throw new ValidationException("Please choose a symptom.");
        }
        this.symptom = symptom;
        setSeverity(severity);
    }

    public Symptom getSymptom() { return symptom; }
    public int getSeverity() { return severity; }

    public void setSeverity(int severity) {
        if (severity < MIN_SEVERITY || severity > MAX_SEVERITY) {
            throw new ValidationException("Severity must be from 1 to 5.");
        }
        this.severity = severity;
    }

    /** Points of this entry = points of the symptom x severity. */
    public int getPoints() {
        return symptom.getPoints() * severity;
    }
}
