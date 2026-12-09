package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.EmergencyOverrideController;
import nabz.domain.QueueEntry;

/** UC-3 Perform Emergency Override. Events: getWaitingPatients, selectPatient, enterReason, confirmOverride. */
public class EmergencyOverridePane extends UseCasePane {
    private final EmergencyOverrideController controller;
    private final TableView<QueueEntry> table = new TableView<>();
    private final TextArea reason = new TextArea();

    public EmergencyOverridePane(EmergencyOverrideController controller) {
        super("Emergency Override", "Move a patient who is in real danger to the front of the queue. A written reason is always needed.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Position", 70, (QueueEntry q) -> String.valueOf(q.getQueuePosition())));
        table.getColumns().add(UiUtil.column("Token", 60, (QueueEntry q) -> String.valueOf(q.getTokenNo())));
        table.getColumns().add(UiUtil.column("Patient", 180, (QueueEntry q) -> q.getPatient().getName()));
        table.getColumns().add(UiUtil.column("Doctor", 160, (QueueEntry q) -> q.getDoctor().getName()));
        table.getColumns().add(UiUtil.column("Priority", 130, UiUtil::priorityOf));
        table.getColumns().add(UiUtil.column("Arrived", 80, (QueueEntry q) -> q.getArrivalTime().format(UiUtil.TIME)));
        table.getColumns().add(UiUtil.column("Already moved?", 140, (QueueEntry q) -> q.hasOverride() ? "Yes" : ""));
        table.setPlaceholder(new Label("Nobody is waiting."));

        reason.setPromptText("Write why this patient must go first (at least 5 characters)");
        reason.setPrefRowCount(3);
        reason.setWrapText(true);
        Button reload = new Button("Reload list");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        Button move = new Button("Move to front...");
        move.getStyleClass().add("danger");
        move.setOnAction(e -> UiUtil.guard(this::moveToFront));

        VBox listCard = UiUtil.card("Waiting patients", new HBox(10, reload), table);
        VBox actionCard = UiUtil.card("Override", UiUtil.muted("Select the patient in the list above, write the reason, then click the red button."),
                reason, new HBox(10, move));
        VBox body = new VBox(14, listCard, actionCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.getWaitingPatients());
    }

    private void moveToFront() {
        QueueEntry selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new nabz.exception.ValidationException("Please select a waiting patient from the list.");
        }
        controller.selectPatient(selected.getQueueEntryId());
        String summary = controller.enterReason(reason.getText());
        if (!UiUtil.confirm("Are you sure?", summary + "\n\nThis will be saved in the override log and cannot be removed.")) {
            return;
        }
        QueueEntry moved = controller.confirmOverride();
        reason.clear();
        UiUtil.info("Done", moved.getPatient().getName() + " is now number " + moved.getQueuePosition()
                + " in " + moved.getDoctor().getName() + "'s queue.");
        refresh();
    }
}
