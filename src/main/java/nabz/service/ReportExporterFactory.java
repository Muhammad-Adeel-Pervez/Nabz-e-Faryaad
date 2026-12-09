package nabz.service;

import nabz.exception.ValidationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Factory: gives the right exporter for a format name. */
public class ReportExporterFactory {
    private final Map<String, Supplier<ReportExporter>> exporters = new LinkedHashMap<>();

    public ReportExporterFactory() {
        exporters.put("PDF", PdfReportExporter::new);
        exporters.put("CSV", CsvReportExporter::new);
    }

    public ReportExporter create(String format) {
        Supplier<ReportExporter> supplier = format == null ? null : exporters.get(format.toUpperCase());
        if (supplier == null) {
            throw new ValidationException("This export format is not available: " + format);
        }
        return supplier.get();
    }

    public List<String> getAvailableFormats() {
        return new ArrayList<>(exporters.keySet());
    }
}
