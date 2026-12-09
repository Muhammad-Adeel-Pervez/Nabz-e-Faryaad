package nabz.domain;

import nabz.exception.ValidationException;

/** A symptom the nurse can pick. It owns its points (Information Expert). */
public class Symptom {
    private final int symptomId;
    private String name;
    private int points;

    public Symptom(int symptomId, String name, int points) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Symptom name is required.");
        }
        this.symptomId = symptomId;
        this.name = name.trim();
        setPoints(points);
    }

    public int getSymptomId() { return symptomId; }
    public String getName() { return name; }
    public int getPoints() { return points; }

    public void setPoints(int points) {
        if (points < 0 || points > 100) {
            throw new ValidationException("Points must be between 0 and 100.");
        }
        this.points = points;
    }

    @Override
    public String toString() { return name; }
}
