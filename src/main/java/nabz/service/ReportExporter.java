package nabz.service;

import nabz.domain.AnalyticalReport;

import java.io.File;

/** Strategy: PDF and CSV exporters can be changed without changing the controller. */
public interface ReportExporter {
    File export(AnalyticalReport report);
}
