package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.DutyController;
import nabz.domain.Duty;
import nabz.domain.Room;
import nabz.domain.User;
import nabz.exception.ValidationException;
import nabz.service.RosterService;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Clinic management: the weekly duty roster of all staff (doctors, nurses, receptionists, support staff). */
public class DutyRosterPane extends UseCasePane {
    private final DutyController controller;
    private final DatePicker weekPicker = new DatePicker(LocalDate.now());
    private final Label weekLabel = new Label();
    private final TableView<User> staffTable = new TableView<>();
    private final TableView<Duty> dutyTable = new TableView<>();
    private final Label gaps = new Label();
    private final DatePicker dutyDate = new DatePicker(LocalDate.now());
    private final TextField start = new TextField("08:00");
    private final TextField end = new TextField("14:00");
    private final TextField dutyName = new TextField();
    private final ComboBox<Room> roomBox = new ComboBox<>();
    private List<Duty> weekDuties = new ArrayList<>();
    private LocalDate monday = RosterService.weekStart(LocalDate.now());

    public DutyRosterPane(DutyController controller) {
        super("Duty Roster", "Plan the duties of every staff member for each week. Doctors follow their working schedule and room.");
        this.controller = controller;

        Button prev = new Button("< Previous week");
        prev.setOnAction(e -> UiUtil.guard(() -> moveWeek(-1)));
        Button next = new Button("Next week >");
        next.setOnAction(e -> UiUtil.guard(() -> moveWeek(1)));
        Button show = new Button("Show week");
        show.setOnAction(e -> UiUtil.guard(this::refresh));
        Button generate = UiUtil.primary("Generate roster for this week");
        generate.setOnAction(e -> UiUtil.guard(this::generate));
        weekLabel.getStyleClass().add("card-title");

        staffTable.getColumns().add(UiUtil.column("Staff", 160, (User u) -> u.getName()));
        staffTable.getColumns().add(UiUtil.column("Role", 100, (User u) -> u.getRole()));
        for (int i = 0; i < 7; i++) {
            int dayIndex = i;
            String title = DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            staffTable.getColumns().add(UiUtil.column(title, 95, (User u) -> cell(u, dayIndex)));
        }
        staffTable.getColumns().add(UiUtil.column("Hours", 55, (User u) -> String.format("%.0f", hours(u))));
        staffTable.setPlaceholder(new Label("No staff."));
        staffTable.setPrefHeight(300);
        staffTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showStaffDuties());

        VBox weekCard = UiUtil.card("Week roster", new HBox(10, prev, weekPicker, show, next, generate), weekLabel, staffTable,
                UiUtil.muted("Times are shown per day. Past days are never changed. Doctors' duties come from their working hours."));

        dutyTable.getColumns().add(UiUtil.column("Date", 110, (Duty d) -> d.getDate().format(java.time.format.DateTimeFormatter.ofPattern("EEE dd MMM"))));
        dutyTable.getColumns().add(UiUtil.column("Time", 110, (Duty d) -> d.getStart() + "-" + d.getEnd()));
        dutyTable.getColumns().add(UiUtil.column("Duty", 200, (Duty d) -> d.getName()));
        dutyTable.getColumns().add(UiUtil.column("Room", 70, (Duty d) -> d.getRoom() == null ? "" : d.getRoom().getRoomNo()));
        dutyTable.getColumns().add(UiUtil.column("Made by", 90, (Duty d) -> d.isAuto() ? "Automatic" : "Admin"));
        dutyTable.setPlaceholder(new Label("Select a staff member above to see and change the duties."));
        dutyTable.setPrefHeight(200);
        Button remove = new Button("Remove selected duty");
        remove.setOnAction(e -> UiUtil.guard(this::removeDuty));

        dutyName.setPromptText("For example: Training, Pharmacy counter");
        start.setPrefWidth(70);
        end.setPrefWidth(70);
        Button add = UiUtil.primary("Add duty to selected staff");
        add.setOnAction(e -> UiUtil.guard(this::addDuty));
        HBox addRow = new HBox(10, new Label("Date"), dutyDate, new Label("From"), start, new Label("To"), end);
        HBox addRow2 = new HBox(10, new Label("Duty"), dutyName, new Label("Room"), roomBox, add);
        VBox staffCard = UiUtil.card("Duties of the selected staff member", dutyTable, remove, addRow, addRow2);

        gaps.setWrapText(true);
        VBox gapCard = UiUtil.card("Coverage check (08:00-20:00, Monday to Saturday)", gaps);

        VBox body = new VBox(14, weekCard, staffCard, gapCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    private String cell(User u, int dayIndex) {
        LocalDate day = monday.plusDays(dayIndex);
        String text = weekDuties.stream().filter(d -> d.getStaff() == u && d.getDate().equals(day))
                .map(d -> d.getStart() + "-" + d.getEnd()).collect(Collectors.joining(", "));
        return text.isEmpty() ? "off" : text;
    }

    private double hours(User u) {
        return weekDuties.stream().filter(d -> d.getStaff() == u).mapToDouble(Duty::getHours).sum();
    }

    @Override
    public void refresh() {
        LocalDate chosen = weekPicker.getValue() == null ? LocalDate.now() : weekPicker.getValue();
        monday = RosterService.weekStart(chosen);
        weekDuties = controller.getWeek(monday);
        weekLabel.setText("Week of " + monday + " to " + monday.plusDays(6));
        User selected = staffTable.getSelectionModel().getSelectedItem();
        List<User> staff = controller.getStaff();
        staffTable.getItems().setAll(staff);
        staffTable.refresh();
        if (selected != null) {
            staff.stream().filter(u -> u.getUserId() == selected.getUserId()).findFirst()
                    .ifPresent(u -> staffTable.getSelectionModel().select(u));
        }
        roomBox.setItems(FXCollections.observableArrayList(controller.getActiveRooms()));
        showStaffDuties();
        List<String> list = controller.getGaps(monday);
        gaps.setText(list.isEmpty() ? "Every hour of the opening time has a doctor, a nurse and a receptionist on duty."
                : String.join("\n", list));
        gaps.getStyleClass().removeAll("warn-text", "big-result");
        gaps.getStyleClass().add(list.isEmpty() ? "big-result" : "warn-text");
    }

    private void showStaffDuties() {
        User selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            dutyTable.getItems().clear();
            return;
        }
        dutyTable.getItems().setAll(weekDuties.stream().filter(d -> d.getStaff() == selected).collect(Collectors.toList()));
    }

    private void moveWeek(int weeks) {
        LocalDate base = weekPicker.getValue() == null ? LocalDate.now() : weekPicker.getValue();
        weekPicker.setValue(base.plusWeeks(weeks));
        refresh();
    }

    private void generate() {
        LocalDate chosen = weekPicker.getValue() == null ? LocalDate.now() : weekPicker.getValue();
        if (!UiUtil.confirm("Generate roster", "Make the automatic duties for the week of " + RosterService.weekStart(chosen)
                + "?\nOld automatic duties of this week (from today on) are replaced. Duties you added by hand are kept.")) {
            return;
        }
        RosterService.Result result = controller.generateWeek(chosen);
        refresh();
        String text = result.created() + " duties were made, " + result.removed() + " old automatic duties were replaced.";
        if (!result.notes().isEmpty()) {
            text += "\n\nPlease check:\n" + String.join("\n", result.notes());
        }
        UiUtil.info("Roster ready", text);
    }

    private void addDuty() {
        User selected = requireStaff();
        controller.addDuty(selected, dutyDate.getValue(), start.getText(), end.getText(), dutyName.getText(), roomBox.getValue());
        dutyName.clear();
        refresh();
    }

    private void removeDuty() {
        Duty selected = dutyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new ValidationException("Please select a duty from the list.");
        }
        controller.removeDuty(selected);
        refresh();
    }

    private User requireStaff() {
        User u = staffTable.getSelectionModel().getSelectedItem();
        if (u == null) {
            throw new ValidationException("Please select a staff member in the week roster.");
        }
        return u;
    }
}
