package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.FeeController;
import nabz.domain.Money;
import nabz.domain.Specialty;
import nabz.exception.ValidationException;

/** The admin sets the consultation fee of every specialty. The reception uses it when making a bill. */
public class FeesPane extends UseCasePane {
    private final FeeController controller;
    private final TableView<Specialty> table = new TableView<>();
    private final TextField fee = new TextField();

    public FeesPane(FeeController controller) {
        super("Consultation Fees", "The fee a patient pays for a visit to a doctor of each specialty.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Specialty", 260, (Specialty s) -> s.getName()));
        table.getColumns().add(UiUtil.column("Consultation fee", 160, (Specialty s) -> {
            long f = controller.getFee(s);
            return f < 0 ? "Not set" : Money.format(f);
        }));
        table.setPlaceholder(new Label("No specialties."));
        table.setPrefHeight(240);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            long f = b == null ? -1 : controller.getFee(b);
            fee.setText(f < 0 ? "" : String.valueOf(f));
        });

        fee.setPrefWidth(120);
        Button save = UiUtil.primary("Save fee");
        save.setOnAction(e -> UiUtil.guard(this::save));
        VBox card = UiUtil.card("Fees", table, new HBox(10, new Label("Fee (Rs)"), fee, save),
                UiUtil.muted("A fee must be set before the reception can bill a visit of that specialty."));
        VBox body = new VBox(card);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        Specialty selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(controller.openFees());
        table.refresh();
        if (selected != null) {
            table.getItems().stream().filter(s -> s.getSpecialtyId() == selected.getSpecialtyId()).findFirst()
                    .ifPresent(s -> table.getSelectionModel().select(s));
        }
    }

    private void save() {
        Specialty selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new ValidationException("Please select a specialty.");
        }
        controller.setFee(selected, UiUtil.parseInt(fee.getText(), "Fee"));
        refresh();
    }
}
