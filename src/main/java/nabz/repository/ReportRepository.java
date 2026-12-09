package nabz.repository;

import nabz.domain.AnalyticalReport;
import nabz.domain.ClinicAdmin;

public class ReportRepository extends BaseRepository<AnalyticalReport> {
    private final UserRepository userRepo;

    public ReportRepository(DataSource ds, UserRepository userRepo) {
        super(ds);
        this.userRepo = userRepo;
    }

    @Override protected int idOf(AnalyticalReport r) { return r.getReportId(); }

    @Override
    protected void persist(AnalyticalReport r) {
        upsert("UPDATE ANALYTICAL_REPORT SET report_type = ?, from_date = ?, to_date = ?, generated_at = ?, admin_id = ? WHERE report_id = ?",
                new Object[]{r.getReportType(), r.getFromDate(), r.getToDate(), r.getGeneratedAt(), r.getAdmin().getUserId(), r.getReportId()},
                "INSERT INTO ANALYTICAL_REPORT (report_id, report_type, from_date, to_date, generated_at, admin_id) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{r.getReportId(), r.getReportType(), r.getFromDate(), r.getToDate(), r.getGeneratedAt(), r.getAdmin().getUserId()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM ANALYTICAL_REPORT WHERE report_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (AnalyticalReport r : dataSource.query("SELECT * FROM ANALYTICAL_REPORT ORDER BY report_id",
                rs -> new AnalyticalReport(rs.getInt("report_id"), rs.getString("report_type"), DataSource.readDate(rs, "from_date"),
                        DataSource.readDate(rs, "to_date"), DataSource.readDateTime(rs, "generated_at"),
                        (ClinicAdmin) userRepo.findById(rs.getInt("admin_id"))))) {
            records.put(r.getReportId(), r);
        }
        seedIds("report");
    }
}
