package nabz.domain;

/** The answer of a priority calculation: a score and the level that belongs to it. */
public class PriorityResult {
    private final int score;
    private final PriorityLevel level;

    public PriorityResult(int score, PriorityLevel level) {
        this.score = score;
        this.level = level;
    }

    public int getScore() { return score; }
    public PriorityLevel getLevel() { return level; }
}
