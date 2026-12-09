package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.PharmacyController;
import nabz.domain.Dispensing;
import nabz.domain.Money;
import nabz.domain.Prescription;
import nabz.exception.ValidationException;
import nabz.service.PharmacyService;

import java.util.List;

/** Pharmacy: give the medicines of a prescription to the patient. The stock goes down by itself. */
public class DispensePane extends UseCasePane {
    private final PharmacyController controller;
    private final TableView<Prescription> table = new TableView<>();
    private final TextArea details = new TextArea();
    private final Button give = UiUtil.primary("Give medicines to patient");

    public DispensePane(PharmacyController controller) {
        super("Dispense Medicines", "Prescriptions that were written by the doctors and are waiting for the pharmacy.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Rx no.", 70, (Prescription p) -> String.valueOf(p.getPrescriptionId())));
        table.getColumns().add(UiUtil.column("Patient", 180, (Prescription p) -> p.getConsultation().getPatient().getName()));
        table.getColumns().add(UiUtil.column("Doctor", 170, (Prescription p) -> p.getConsultation().getAppointment().getDoctor().getName()));
        table.getColumns().add(UiUtil.column("Written", 140, (Prescription p) -> p.getIssuedAt().format(UiUtil.DATE_TIME)));
        table.getColumns().add(UiUtil.column("Medicines", 80, (Prescription p) -> String.valueOf(p.getItems().size())));
        table.setPlaceholder(new Label("No prescriptions are waiting."));
        table.setPrefHeight(200);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showDetails());

        Button reload = new Button("Reload");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        VBox listCard = UiUtil.card("Waiting prescriptions", reload, table);

        details.setEditable(false);
        details.setWrapText(true);
        details.setPrefRowCount(8);
        details.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace;");
        give.setOnAction(e -> UiUtil.guard(this::give));
        VBox detailCard = UiUtil.card("Check before giving", details, new HBox(10, give),
                UiUtil.muted("All medicines are given together. If one is missing in stock, nothing is given and the stock stays the same."));

        VBox body = new VBox(14, listCard, detailCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.openDispensing());
        showDetails();
    }

    private void showDetails() {
        Prescription selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            details.setText("Select a prescription above.");
            give.setDisable(true);
            return;
        }
        List<PharmacyService.LinePlan> plans = controller.preview(selected);
        StringBuilder sb = new StringBuilder();
        long total = 0;
        boolean allOk = true;
        for (PharmacyService.LinePlan p : plans) {
            sb.append(p.itemNo()).append(". ").append(p.item().getMedicineName()).append(", ").append(p.item().getDose()).append(", ")
                    .append(p.item().getTimesPerDay()).append(" x ").append(p.item().getDays()).append(" days = ")
                    .append(p.quantity()).append(" units\n   ").append(p.ok() ? "OK: " : "PROBLEM: ").append(p.message());
            if (p.ok()) {
                long line = p.quantity() * p.medicine().getUnitPrice();
                total += line;
                sb.append(" | ").append(Money.format(line));
            } else {
                allOk = false;
            }
            sb.append("\n");
        }
        sb.append("\n").append(allOk ? "Medicine total: " + Money.format(total) : "Cannot give yet. Solve the problem lines first.");
        details.setText(sb.toString());
        give.setDisable(!allOk);
    }

    private void give() {
        Prescription selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new ValidationException("Please select a prescription.");
        }
        Dispensing d = controller.dispense(selected);
        refresh();
        UiUtil.info("Medicines given", "Medicines of prescription " + selected.getPrescriptionId() + " were given. Total "
                + Money.format(d.getTotal()) + ". The stock is updated and the reception can make the bill.");
    }
}
