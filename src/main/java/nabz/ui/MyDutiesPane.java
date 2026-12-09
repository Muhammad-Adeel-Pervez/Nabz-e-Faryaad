package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.DutyController;
import nabz.domain.Duty;
import nabz.service.RosterService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Every staff member (doctor, nurse, receptionist, admin, support) sees their own duties of a week here. */
public class MyDutiesPane extends UseCasePane {
    private final DutyController controller;
    private final DatePicker weekPicker = new DatePicker(LocalDate.now());
    private final TableView<Duty> table = new TableView<>();
    private final Label summary = new Label();

    public MyDutiesPane(DutyController controller) {
        super("My Duties", "See your duties for the week: day, time, work and room.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Date", 130, (Duty d) -> d.getDate().format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy"))));
        table.getColumns().add(UiUtil.column("Time", 120, (Duty d) -> d.getStart() + "-" + d.getEnd()));
        table.getColumns().add(UiUtil.column("Duty", 230, (Duty d) -> d.getName()));
        table.getColumns().add(UiUtil.column("Room", 220, (Duty d) -> d.getRoom() == null ? "" : d.getRoom().toString()));
        table.setPlaceholder(new Label("No duties in this week."));

        Button prev = new Button("< Previous week");
        prev.setOnAction(e -> UiUtil.guard(() -> move(-1)));
        Button next = new Button("Next week >");
        next.setOnAction(e -> UiUtil.guard(() -> move(1)));
        Button show = UiUtil.primary("Show week");
        show.setOnAction(e -> UiUtil.guard(this::refresh));
        summary.getStyleClass().add("card-title");

        VBox card = UiUtil.card("My week", new HBox(10, prev, weekPicker, show, next), summary, table);
        VBox body = new VBox(card);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        LocalDate chosen = weekPicker.getValue() == null ? LocalDate.now() : weekPicker.getValue();
        LocalDate monday = RosterService.weekStart(chosen);
        List<Duty> duties = controller.getMyDuties(monday);
        table.getItems().setAll(duties);
        double hours = duties.stream().mapToDouble(Duty::getHours).sum();
        summary.setText("Week of " + monday + "   |   " + duties.size() + " duties, " + String.format("%.0f", hours) + " hours");
    }

    private void move(int weeks) {
        LocalDate base = weekPicker.getValue() == null ? LocalDate.now() : weekPicker.getValue();
        weekPicker.setValue(base.plusWeeks(weeks));
        refresh();
    }
}
