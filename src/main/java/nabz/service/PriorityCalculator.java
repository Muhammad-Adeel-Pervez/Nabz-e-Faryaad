package nabz.service;

import nabz.domain.PriorityResult;
import nabz.domain.Symptom;
import nabz.domain.SymptomAssessment;

import java.util.Map;

/** Strategy: controllers use this interface, so the scoring method can change without changing them. */
public interface PriorityCalculator {
    PriorityResult calculate(SymptomAssessment assessment);

    /** Score for a sample made of symptom and severity, without saving anything. */
    PriorityResult preview(Map<Symptom, Integer> sample);
}
