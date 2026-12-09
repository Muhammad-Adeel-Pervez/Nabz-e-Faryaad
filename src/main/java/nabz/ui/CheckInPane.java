package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.CheckInController;
import nabz.domain.Appointment;
import nabz.domain.QueueEntry;

/** UC-2 Check In Patient. Events: findAppointment, checkInPatient. */
public class CheckInPane extends UseCasePane {
    private final CheckInController controller;
    private final TableView<Appointment> table = new TableView<>();
    private final Label result = new Label();

    public CheckInPane(CheckInController controller) {
        super("Check In Patient", "When a patient arrives, find the appointment and check the patient in. The patient gets a token number.");
        this.controller = controller;

        TextField search = new TextField();
        search.setPromptText("Appointment number, patient name or phone");
        search.setPrefWidth(320);
        Button find = UiUtil.primary("Find appointment");
        find.setOnAction(e -> UiUtil.guard(() -> findAppointment(search.getText())));
        search.setOnAction(e -> find.fire());

        table.getColumns().add(UiUtil.column("No.", 60, (Appointment a) -> String.valueOf(a.getAppointmentId())));
        table.getColumns().add(UiUtil.column("Patient", 190, (Appointment a) -> a.getPatient().getName()));
        table.getColumns().add(UiUtil.column("Doctor", 170, (Appointment a) -> a.getDoctor().getName()));
        table.getColumns().add(UiUtil.column("Room", 80, (Appointment a) -> a.getDoctor().getRoomLabel(a.getDate()).replace("Room ", "")));
        table.getColumns().add(UiUtil.column("Expected time", 135, (Appointment a) -> a.getExpectedTime().format(UiUtil.TIME)));
        table.getColumns().add(UiUtil.column("Type", 90, (Appointment a) -> a.isWalkIn() ? "Walk-in" : "Booked"));
        table.getColumns().add(UiUtil.column("Status", 130, (Appointment a) -> a.getStatus().name().replace('_', ' ')));
        table.setPlaceholder(new Label("No appointments today."));

        Button checkIn = UiUtil.primary("Check in selected patient");
        checkIn.setOnAction(e -> UiUtil.guard(this::checkIn));
        Button reload = new Button("Reload list");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        result.getStyleClass().add("big-result");

        VBox card = UiUtil.card("Today's appointments", new HBox(10, search, find, reload), table,
                new HBox(10, checkIn), result,
                UiUtil.muted("A patient with no appointment: use Book Appointment and choose 'Book as walk-in'."));
        VBox body = new VBox(card);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.getTodaysAppointments());
    }

    private void findAppointment(String text) {
        Appointment found = controller.findAppointment(text);
        if (found == null) {
            UiUtil.info("Not found", "No open appointment for today matches this search.");
            return;
        }
        refresh();
        table.getItems().stream().filter(a -> a.getAppointmentId() == found.getAppointmentId()).findFirst().ifPresent(a -> {
            table.getSelectionModel().select(a);
            table.scrollTo(a);
        });
    }

    private void checkIn() {
        Appointment selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new nabz.exception.ValidationException("Please select an appointment from the list.");
        }
        QueueEntry entry = controller.checkInPatient(selected.getAppointmentId());
        result.setText("Token No. " + entry.getTokenNo() + "   |   Expected wait: " + controller.getExpectedWait() + " minutes");
        UiUtil.info("Checked in", selected.getPatient().getName() + " is checked in.\n\nToken number: " + entry.getTokenNo()
                + "\nExpected wait: " + controller.getExpectedWait() + " minutes"
                + (selected.getDoctor().getRoomLabel(selected.getDate()).isEmpty() ? "" : "\nDoctor: " + selected.getDoctor().getName() + ", " + selected.getDoctor().getRoomLabel(selected.getDate()))
                + "\n\nThe triage nurse will see the patient next.");
        refresh();
    }
}
