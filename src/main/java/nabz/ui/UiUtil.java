package nabz.ui;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import nabz.domain.QueueEntry;
import nabz.domain.SymptomAssessment;
import nabz.exception.DataAccessException;
import nabz.exception.ValidationException;

import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/** Small helpers used by all screens. */
public final class UiUtil {
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private UiUtil() {
    }

    /** Runs a button action. Every error is shown to the user in a clear message. */
    public static void guard(Runnable action) {
        try {
            action.run();
        } catch (ValidationException e) {
            show(Alert.AlertType.WARNING, "Please check", e.getMessage());
        } catch (DataAccessException e) {
            show(Alert.AlertType.ERROR, "Database problem", e.getMessage());
        } catch (RuntimeException e) {
            show(Alert.AlertType.ERROR, "Something went wrong", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    public static void info(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    public static void error(String title, String message) {
        show(Alert.AlertType.ERROR, title, message);
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(null);
        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    public static <T> TableColumn<T, String> column(String title, double width, Function<T, String> value) {
        TableColumn<T, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(value.apply(c.getValue())));
        return col;
    }

    public static Label heading(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("heading");
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("subheading");
        l.setWrapText(true);
        return l;
    }

    public static Button primary(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("primary");
        return b;
    }

    /** A white box with a title. */
    public static VBox card(String title, Node... content) {
        VBox box = new VBox(10);
        box.getStyleClass().add("card");
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        box.getChildren().add(t);
        box.getChildren().addAll(content);
        return box;
    }

    public static GridPane form() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(2, 0, 2, 0));
        return grid;
    }

    /** Adds a label and a field to a form grid. */
    public static void addRow(GridPane grid, int row, String label, Node field) {
        grid.add(new Label(label), 0, row);
        grid.add(field, 1, row);
        GridPane.setHgrow(field, Priority.ALWAYS);
    }

    public static int parseInt(String text, String fieldName) {
        try {
            return Integer.parseInt(text.trim());
        } catch (RuntimeException e) {
            throw new ValidationException(fieldName + " must be a whole number.");
        }
    }

    public static double parseDouble(String text, String fieldName) {
        try {
            return Double.parseDouble(text.trim());
        } catch (RuntimeException e) {
            throw new ValidationException(fieldName + " must be a number.");
        }
    }

    /** Colours a label with the colour of a priority level. */
    public static void styleLevel(Label label, nabz.domain.PriorityLevel level) {
        label.getStyleClass().removeIf(c -> c.startsWith("level-"));
        if (level != null) {
            label.getStyleClass().add("level-" + level.name().toLowerCase());
        }
    }

    /** Priority text of a waiting patient, for example: HIGH (47). */
    public static String priorityOf(QueueEntry q) {
        SymptomAssessment a = q.getLatestAssessment();
        return a == null || a.getPriorityLevel() == null ? "Not assessed" : a.getPriorityLevel() + " (" + a.getPriorityScore() + ")";
    }
}
