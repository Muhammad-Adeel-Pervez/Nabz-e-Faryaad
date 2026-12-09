package nabz.controller;

import nabz.domain.AnalyticalReport;
import nabz.domain.ClinicAdmin;
import nabz.exception.ValidationException;
import nabz.domain.Doctor;
import nabz.repository.DoctorRepository;
import nabz.repository.QueueRepository;
import nabz.repository.ReportRepository;
import nabz.service.ReportExporter;
import nabz.service.ReportExporterFactory;

import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** UC-12 View Analytics Reports. */
public class AnalyticsController {
    public static final List<String> REPORT_TYPES = List.of(
            "Full Summary", "Busiest Hours", "Average Wait Time", "Doctor Load", "Emergency Overrides");

    private final QueueRepository queueRepo;
    private final ReportRepository reportRepo;
    private final ReportExporterFactory exporterFactory;
    private final DoctorRepository doctorRepo;
    private final Session session;
    private AnalyticalReport currentReport;

    public AnalyticsController(QueueRepository queueRepo, ReportRepository reportRepo,
                               ReportExporterFactory exporterFactory, DoctorRepository doctorRepo, Session session) {
        this.queueRepo = queueRepo;
        this.doctorRepo = doctorRepo;
        this.reportRepo = reportRepo;
        this.exporterFactory = exporterFactory;
        this.session = session;
    }

    public List<String> openAnalytics() {
        session.currentAs(ClinicAdmin.class);
        return REPORT_TYPES;
    }

    public List<Doctor> getDoctors() { return doctorRepo.findAll(); }

    public List<String> getAvailableFormats() { return exporterFactory.getAvailableFormats(); }

    /** doctorId 0 means all doctors. */
    public Map<String, Object> generateReport(String reportType, LocalDate fromDate, LocalDate toDate, int doctorId) {
        ClinicAdmin admin = session.currentAs(ClinicAdmin.class);
        AnalyticalReport report = admin.createReport(reportType, fromDate, toDate);
        report.compute(queueRepo.findBetween(fromDate, toDate, doctorId));
        reportRepo.save(report);
        currentReport = report;
        return report.getSummary();
    }

    public File exportReport(String format) {
        if (currentReport == null) {
            throw new ValidationException("Please generate a report first.");
        }
        ReportExporter exporter = exporterFactory.create(format);
        return exporter.export(currentReport);
    }
}
