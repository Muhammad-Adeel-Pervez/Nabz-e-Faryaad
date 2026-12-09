package nabz.controller;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.SymptomRepository;
import nabz.repository.TriageRuleRepository;
import nabz.service.PriorityCalculator;

import java.util.*;

/** UC-11 Configure Triage Rules. Changes stay in memory until saveRules(). */
public class TriageRuleController {
    private final SymptomRepository symptomRepo;
    private final TriageRuleRepository ruleRepo;
    private final PriorityCalculator calculator;
    private final Session session;
    private final Map<Integer, Integer> originalPoints = new LinkedHashMap<>();
    private final Map<Integer, int[]> originalRanges = new LinkedHashMap<>();

    public TriageRuleController(SymptomRepository symptomRepo, TriageRuleRepository ruleRepo,
                                PriorityCalculator calculator, Session session) {
        this.symptomRepo = symptomRepo;
        this.ruleRepo = ruleRepo;
        this.calculator = calculator;
        this.session = session;
    }

    public List<Symptom> openTriageRules() {
        session.currentAs(ClinicAdmin.class);
        return symptomRepo.findAll();
    }

    public List<TriageRule> getRules() {
        List<TriageRule> rules = ruleRepo.findAll();
        rules.sort(Comparator.comparingInt(TriageRule::getMinScore));
        return rules;
    }

    public void editRule(int symptomId, int points) {
        session.currentAs(ClinicAdmin.class);
        Symptom symptom = symptomRepo.findById(symptomId);
        if (symptom == null) {
            throw new ValidationException("Please select a symptom.");
        }
        originalPoints.putIfAbsent(symptomId, symptom.getPoints());
        symptom.setPoints(points);
    }

    public void editLevel(int ruleId, int minScore, int maxScore, int maxWaitMinutes) {
        session.currentAs(ClinicAdmin.class);
        TriageRule rule = ruleRepo.findById(ruleId);
        if (rule == null) {
            throw new ValidationException("Please select a level.");
        }
        originalRanges.putIfAbsent(ruleId, new int[]{rule.getMinScore(), rule.getMaxScore(), rule.getMaxWaitMinutes()});
        rule.updateRange(minScore, maxScore, maxWaitMinutes);
    }

    public Symptom addSymptom(String name, int points) {
        session.currentAs(ClinicAdmin.class);
        if (name != null && symptomRepo.findByName(name) != null) {
            throw new ValidationException("This symptom already exists.");
        }
        Symptom symptom = new Symptom(IdGenerator.next("symptom"), name, points);
        symptomRepo.save(symptom);
        return symptom;
    }

    public PriorityResult previewScore(Map<Symptom, Integer> sampleSymptoms) {
        if (sampleSymptoms == null || sampleSymptoms.isEmpty()) {
            throw new ValidationException("Please choose at least one sample symptom.");
        }
        return calculator.preview(sampleSymptoms);
    }

    public void saveRules() {
        session.currentAs(ClinicAdmin.class);
        validateLevels();
        List<Symptom> changed = new ArrayList<>();
        originalPoints.keySet().forEach(id -> changed.add(symptomRepo.findById(id)));
        symptomRepo.saveAll(changed);
        originalRanges.keySet().forEach(id -> ruleRepo.save(ruleRepo.findById(id)));
        originalPoints.clear();
        originalRanges.clear();
    }

    /** Puts back the saved values. */
    public void discardChanges() {
        originalPoints.forEach((id, points) -> symptomRepo.findById(id).setPoints(points));
        originalRanges.forEach((id, r) -> ruleRepo.findById(id).updateRange(r[0], r[1], r[2]));
        originalPoints.clear();
        originalRanges.clear();
    }

    /** The levels must start at 0 and follow each other with no gap and no overlap. */
    private void validateLevels() {
        List<TriageRule> rules = getRules();
        if (rules.isEmpty()) {
            return;
        }
        if (rules.get(0).getMinScore() != 0) {
            throw new ValidationException("The lowest level must start at score 0.");
        }
        for (int i = 1; i < rules.size(); i++) {
            TriageRule previous = rules.get(i - 1);
            TriageRule next = rules.get(i);
            if (next.getMinScore() != previous.getMaxScore() + 1) {
                throw new ValidationException("Score ranges of " + previous.getLevelName() + " and "
                        + next.getLevelName() + " have a gap or overlap.");
            }
        }
    }
}
