package nabz.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** A report. It works out its own figures from the queue entries (Information Expert). */
public class AnalyticalReport {
    private final int reportId;
    private final String reportType;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final LocalDateTime generatedAt;
    private final ClinicAdmin admin;

    private final Map<Integer, Integer> patientsByHour = new TreeMap<>();
    private final Map<LocalDate, Double> waitTrend = new TreeMap<>();
    private final Map<String, Integer> patientsPerDoctor = new LinkedHashMap<>();
    private double averageWait;
    private int overrideCount;
    private int totalPatients;

    public AnalyticalReport(int reportId, String reportType, LocalDate fromDate, LocalDate toDate,
                            LocalDateTime generatedAt, ClinicAdmin admin) {
        this.reportId = reportId;
        this.reportType = reportType;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.generatedAt = generatedAt;
        this.admin = admin;
    }

    public void compute(List<QueueEntry> entries) {
        patientsByHour.clear();
        waitTrend.clear();
        patientsPerDoctor.clear();
        totalPatients = entries.size();
        overrideCount = 0;
        long totalWait = 0;
        int waitCount = 0;
        Map<LocalDate, long[]> perDay = new TreeMap<>();
        for (QueueEntry e : entries) {
            patientsByHour.merge(e.getArrivalTime().getHour(), 1, Integer::sum);
            patientsPerDoctor.merge(e.getDoctor().getName(), 1, Integer::sum);
            if (e.hasOverride()) {
                overrideCount++;
            }
            if (e.getCalledAt() != null) {
                long minutes = Duration.between(e.getArrivalTime(), e.getCalledAt()).toMinutes();
                totalWait += minutes;
                waitCount++;
                long[] sum = perDay.computeIfAbsent(e.getArrivalTime().toLocalDate(), d -> new long[2]);
                sum[0] += minutes;
                sum[1]++;
            }
        }
        averageWait = waitCount == 0 ? 0 : (double) totalWait / waitCount;
        perDay.forEach((day, s) -> waitTrend.put(day, (double) s[0] / s[1]));
    }

    public Map<String, Object> getSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalPatients", totalPatients);
        summary.put("busiestHours", new TreeMap<>(patientsByHour));
        summary.put("busiestHour", busiestHourText());
        summary.put("averageWaitTime", Math.round(averageWait * 10) / 10.0);
        summary.put("waitTrend", new TreeMap<>(waitTrend));
        summary.put("patientsPerDoctor", new LinkedHashMap<>(patientsPerDoctor));
        summary.put("overrideCount", overrideCount);
        return summary;
    }

    private String busiestHourText() {
        return patientsByHour.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(e -> String.format("%02d:00 - %02d:00 (%d patients)", e.getKey(), e.getKey() + 1, e.getValue()))
                .orElse("No data");
    }

    public int getReportId() { return reportId; }
    public String getReportType() { return reportType; }
    public LocalDate getFromDate() { return fromDate; }
    public LocalDate getToDate() { return toDate; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public ClinicAdmin getAdmin() { return admin; }
}
