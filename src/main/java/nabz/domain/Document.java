package nabz.domain;

import java.util.ArrayList;
import java.util.List;

/** A simple printable document (used for the prescription). */
public class Document {
    private final String title;
    private final List<String> lines = new ArrayList<>();

    public Document(String title) {
        this.title = title;
    }

    public void addLine(String line) {
        lines.add(line);
    }

    public String getTitle() {
        return title;
    }

    public List<String> getLines() {
        return new ArrayList<>(lines);
    }

    public String getText() {
        StringBuilder sb = new StringBuilder(title).append("\n");
        sb.append("=".repeat(Math.max(10, title.length()))).append("\n");
        for (String l : lines) {
            sb.append(l).append("\n");
        }
        return sb.toString();
    }
}
