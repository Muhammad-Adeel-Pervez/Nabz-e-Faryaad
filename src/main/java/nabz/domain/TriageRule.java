package nabz.domain;

import nabz.exception.ValidationException;

/** Says which score range belongs to which priority level. */
public class TriageRule {
    private final int ruleId;
    private final PriorityLevel levelName;
    private int minScore;
    private int maxScore;
    private int maxWaitMinutes;

    public TriageRule(int ruleId, PriorityLevel levelName, int minScore, int maxScore, int maxWaitMinutes) {
        this.ruleId = ruleId;
        this.levelName = levelName;
        updateRange(minScore, maxScore, maxWaitMinutes);
    }

    public void updateRange(int minScore, int maxScore, int maxWaitMinutes) {
        if (minScore < 0 || maxScore < minScore) {
            throw new ValidationException("Score range is not correct for " + levelName + ".");
        }
        if (maxWaitMinutes < 0) {
            throw new ValidationException("Maximum wait cannot be negative.");
        }
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.maxWaitMinutes = maxWaitMinutes;
    }

    public boolean matches(int score) {
        return score >= minScore && score <= maxScore;
    }

    public int getRuleId() { return ruleId; }
    public PriorityLevel getLevelName() { return levelName; }
    public int getMinScore() { return minScore; }
    public int getMaxScore() { return maxScore; }
    public int getMaxWaitMinutes() { return maxWaitMinutes; }
}
