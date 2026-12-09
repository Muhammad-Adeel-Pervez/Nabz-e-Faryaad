package nabz.repository;

import nabz.domain.PriorityLevel;
import nabz.domain.TriageRule;

public class TriageRuleRepository extends BaseRepository<TriageRule> {
    public TriageRuleRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(TriageRule r) { return r.getRuleId(); }

    @Override
    protected void persist(TriageRule r) {
        upsert("UPDATE TRIAGE_RULE SET level_name = ?, min_score = ?, max_score = ?, max_wait_minutes = ? WHERE rule_id = ?",
                new Object[]{r.getLevelName(), r.getMinScore(), r.getMaxScore(), r.getMaxWaitMinutes(), r.getRuleId()},
                "INSERT INTO TRIAGE_RULE (rule_id, level_name, min_score, max_score, max_wait_minutes) VALUES (?, ?, ?, ?, ?)",
                new Object[]{r.getRuleId(), r.getLevelName(), r.getMinScore(), r.getMaxScore(), r.getMaxWaitMinutes()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM TRIAGE_RULE WHERE rule_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (TriageRule r : dataSource.query("SELECT * FROM TRIAGE_RULE ORDER BY min_score", rs -> new TriageRule(
                rs.getInt("rule_id"), PriorityLevel.valueOf(rs.getString("level_name")), rs.getInt("min_score"),
                rs.getInt("max_score"), rs.getInt("max_wait_minutes")))) {
            records.put(r.getRuleId(), r);
        }
        seedIds("rule");
    }
}
