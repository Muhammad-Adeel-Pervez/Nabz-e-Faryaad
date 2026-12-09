package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One triage check of a patient. It records its SymptomEntries (Creator) and
 * works out its own score because it owns the data (Information Expert).
 */
public class SymptomAssessment {
    private final int assessmentId;
    private LocalDateTime assessedAt = LocalDateTime.now();
    private final TriageNurse nurse;
    private Double temperature;
    private String bloodPressure;
    private Integer pulse;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private boolean repeatSymptom;
    private String note;
    private final List<SymptomEntry> entries = new ArrayList<>();
    private final List<String> repeatedNames = new ArrayList<>();

    public SymptomAssessment(int assessmentId, TriageNurse nurse) {
        this.assessmentId = assessmentId;
        this.nurse = nurse;
    }

    /** Starts a reassessment from the old one (same symptoms and body checks). */
    public SymptomAssessment(int assessmentId, TriageNurse nurse, SymptomAssessment previous) {
        this(assessmentId, nurse);
        this.temperature = previous.temperature;
        this.bloodPressure = previous.bloodPressure;
        this.pulse = previous.pulse;
        for (SymptomEntry e : previous.entries) {
            entries.add(new SymptomEntry(e.getSymptom(), e.getSeverity()));
        }
    }

    public SymptomEntry addSymptom(Symptom symptom, int severity) {
        for (SymptomEntry e : entries) {
            if (e.getSymptom().getSymptomId() == symptom.getSymptomId()) {
                e.setSeverity(severity);
                return e;
            }
        }
        SymptomEntry entry = new SymptomEntry(symptom, severity);
        entries.add(entry);
        return entry;
    }

    /** Severity 0 removes the symptom. */
    public void updateSymptom(int symptomId, int severity) {
        for (SymptomEntry e : entries) {
            if (e.getSymptom().getSymptomId() == symptomId) {
                if (severity == 0) {
                    entries.remove(e);
                } else {
                    e.setSeverity(severity);
                }
                return;
            }
        }
        throw new ValidationException("This symptom is not in the assessment.");
    }

    public void recordBodyChecks(double temperature, String bloodPressure, int pulse) {
        if (temperature < 30 || temperature > 45) {
            throw new ValidationException("Temperature must be between 30 and 45 C.");
        }
        if (bloodPressure == null || !bloodPressure.matches("\\d{2,3}/\\d{2,3}")) {
            throw new ValidationException("Blood pressure must look like 120/80.");
        }
        if (pulse < 20 || pulse > 250) {
            throw new ValidationException("Pulse must be between 20 and 250.");
        }
        this.temperature = temperature;
        this.bloodPressure = bloodPressure;
        this.pulse = pulse;
    }

    /** Score = points of all symptoms + extra points for dangerous body checks. */
    public int computeScore() {
        int score = 0;
        for (SymptomEntry e : entries) {
            score += e.getPoints();
        }
        if (temperature != null && temperature >= 39.0) {
            score += 5;
        }
        if (pulse != null && (pulse >= 120 || pulse <= 50)) {
            score += 5;
        }
        if (bloodPressure != null) {
            int systolic = Integer.parseInt(bloodPressure.split("/")[0]);
            if (systolic >= 180 || systolic <= 90) {
                score += 5;
            }
        }
        return score;
    }

    public void applyPriority(PriorityResult result) {
        this.priorityScore = result.getScore();
        this.priorityLevel = result.getLevel();
        this.assessedAt = LocalDateTime.now();
    }

    /** Marks the assessment if a symptom also appeared in an earlier visit. */
    public void detectRepeat(List<Symptom> recent) {
        repeatedNames.clear();
        for (SymptomEntry e : entries) {
            for (Symptom old : recent) {
                if (old.getSymptomId() == e.getSymptom().getSymptomId()) {
                    repeatedNames.add(old.getName());
                }
            }
        }
        repeatSymptom = !repeatedNames.isEmpty();
    }

    public void setNote(String note) { this.note = note; }

    // ----- used by the repository when data is loaded -----
    public void restoreState(LocalDateTime assessedAt, Double temperature, String bloodPressure, Integer pulse,
                             int score, PriorityLevel level, boolean repeat, String note) {
        this.assessedAt = assessedAt;
        this.temperature = temperature;
        this.bloodPressure = bloodPressure;
        this.pulse = pulse;
        this.priorityScore = score;
        this.priorityLevel = level;
        this.repeatSymptom = repeat;
        this.note = note;
    }
    public void restoreEntry(SymptomEntry e) { entries.add(e); }

    public int getAssessmentId() { return assessmentId; }
    public LocalDateTime getAssessedAt() { return assessedAt; }
    public TriageNurse getNurse() { return nurse; }
    public Double getTemperature() { return temperature; }
    public String getBloodPressure() { return bloodPressure; }
    public Integer getPulse() { return pulse; }
    public int getPriorityScore() { return priorityScore; }
    public PriorityLevel getPriorityLevel() { return priorityLevel; }
    public boolean isRepeatSymptom() { return repeatSymptom; }
    public List<String> getRepeatedNames() { return new ArrayList<>(repeatedNames); }
    public String getNote() { return note; }
    public List<SymptomEntry> getSymptomEntries() { return new ArrayList<>(entries); }
}
