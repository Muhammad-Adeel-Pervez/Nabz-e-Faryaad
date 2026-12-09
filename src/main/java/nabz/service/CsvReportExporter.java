package nabz.service;

import nabz.domain.AnalyticalReport;
import nabz.exception.ValidationException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class CsvReportExporter implements ReportExporter {
    @Override
    public File export(AnalyticalReport report) {
        List<String> rows = new ArrayList<>();
        for (String line : ReportText.lines(report)) {
            if (!line.isBlank()) {
                rows.add("\"" + line.trim().replace("\"", "\"\"") + "\"");
            }
        }
        File file = ReportText.outputFile(report, "csv");
        try {
            Files.write(file.toPath(), rows, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ValidationException("Cannot save the CSV file: " + e.getMessage());
        }
        return file;
    }
}
