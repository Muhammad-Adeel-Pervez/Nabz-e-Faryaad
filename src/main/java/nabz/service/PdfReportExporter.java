package nabz.service;

import nabz.domain.AnalyticalReport;
import nabz.exception.ValidationException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Writes a simple text PDF without any extra library. */
public class PdfReportExporter implements ReportExporter {
    private static final int LINES_PER_PAGE = 48;

    @Override
    public File export(AnalyticalReport report) {
        File file = ReportText.outputFile(report, "pdf");
        try {
            Files.write(file.toPath(), buildPdf(ReportText.lines(report)));
        } catch (IOException e) {
            throw new ValidationException("Cannot save the PDF file: " + e.getMessage());
        }
        return file;
    }

    private byte[] buildPdf(List<String> lines) {
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += LINES_PER_PAGE) {
            pages.add(lines.subList(i, Math.min(lines.size(), i + LINES_PER_PAGE)));
        }
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) {
            kids.append(4 + 2 * i).append(" 0 R ");
        }
        addObject(pdf, offsets, "<< /Type /Catalog /Pages 2 0 R >>");
        addObject(pdf, offsets, "<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>");
        addObject(pdf, offsets, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for (int i = 0; i < pages.size(); i++) {
            int contentNo = 5 + 2 * i;
            addObject(pdf, offsets, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentNo + " 0 R >>");
            StringBuilder text = new StringBuilder("BT /F1 11 Tf 50 800 Td 15 TL\n");
            for (String line : pages.get(i)) {
                text.append("(").append(escape(line)).append(") Tj T*\n");
            }
            text.append("ET");
            addObject(pdf, offsets, "<< /Length " + text.length() + " >>\nstream\n" + text + "\nendstream");
        }
        int xref = pdf.length();
        pdf.append("xref\n0 ").append(offsets.size() + 1).append("\n0000000000 65535 f \n");
        for (int offset : offsets) {
            pdf.append(String.format("%010d 00000 n \n", offset));
        }
        pdf.append("trailer\n<< /Size ").append(offsets.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private void addObject(StringBuilder pdf, List<Integer> offsets, String body) {
        offsets.add(pdf.length());
        pdf.append(offsets.size()).append(" 0 obj\n").append(body).append("\nendobj\n");
    }

    private String escape(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c >= 32 && c < 127) {
                sb.append(c);
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }
}
