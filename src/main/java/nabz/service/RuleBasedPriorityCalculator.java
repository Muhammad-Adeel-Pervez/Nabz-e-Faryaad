package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.TriageRuleRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Works out the level with the triage rules. It is only a guide for the nurse, not a diagnosis. */
public class RuleBasedPriorityCalculator implements PriorityCalculator {
    private final TriageRuleRepository ruleRepo;

    public RuleBasedPriorityCalculator(TriageRuleRepository ruleRepo) {
        this.ruleRepo = ruleRepo;
    }

    private List<TriageRule> rules() {
        List<TriageRule> rules = ruleRepo.findAll();
        if (rules.isEmpty()) {
            throw new ValidationException("No triage rules are set. Please ask the admin to configure them.");
        }
        return rules;
    }

    @Override
    public PriorityResult calculate(SymptomAssessment assessment) {
        int score = assessment.computeScore();
        return new PriorityResult(score, findRule(score).getLevelName());
    }

    @Override
    public PriorityResult preview(Map<Symptom, Integer> sample) {
        int score = 0;
        for (Map.Entry<Symptom, Integer> e : sample.entrySet()) {
            score += new SymptomEntry(e.getKey(), e.getValue()).getPoints();
        }
        return new PriorityResult(score, findRule(score).getLevelName());
    }

    /** A score above every range gets the highest level. A score below every range gets the lowest. */
    public TriageRule findRule(int score) {
        List<TriageRule> rules = rules();
        for (TriageRule r : rules) {
            if (r.matches(score)) {
                return r;
            }
        }
        Comparator<TriageRule> byMax = Comparator.comparingInt(TriageRule::getMaxScore);
        TriageRule top = rules.stream().max(byMax).get();
        return score > top.getMaxScore() ? top : rules.stream().min(byMax).get();
    }
}
