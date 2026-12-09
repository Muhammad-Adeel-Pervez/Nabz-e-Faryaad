package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.PrescriptionController;
import nabz.domain.Consultation;
import nabz.domain.Document;
import nabz.domain.Prescription;
import nabz.domain.PrescriptionItem;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** UC-9 Write Prescription. Events: startPrescription, addMedicine, savePrescription, printPrescription. */
public class WritePrescriptionPane extends UseCasePane {
    private final PrescriptionController controller;
    private final TableView<Consultation> consultationTable = new TableView<>();
    private final Label patientLabel = new Label("No consultation selected.");
    private final Label earlierLabel = UiUtil.muted("");
    private final TextField medicine = new TextField();
    private final TextField dose = new TextField();
    private final Spinner<Integer> timesPerDay = new Spinner<>(1, 12, 3);
    private final Spinner<Integer> days = new Spinner<>(1, 365, 5);
    private final TableView<PrescriptionItem> itemTable = new TableView<>();
    private final TextArea instructions = new TextArea();
    private final Button printBtn = UiUtil.primary("Print / view prescription");
    private final VBox formCard;
    private int savedId;

    public WritePrescriptionPane(PrescriptionController controller) {
        super("Write Prescription", "Choose a visit of today, add the medicines and save the prescription.");
        this.controller = controller;

        consultationTable.getColumns().add(UiUtil.column("Patient", 190, (Consultation c) -> c.getPatient().getName()));
        consultationTable.getColumns().add(UiUtil.column("Diagnosis", 220, Consultation::getDiagnosis));
        consultationTable.getColumns().add(UiUtil.column("Time", 80, (Consultation c) -> c.getEndTime().format(UiUtil.TIME)));
        consultationTable.getColumns().add(UiUtil.column("Prescription", 110, (Consultation c) -> c.getPrescription() == null ? "" : "Started"));
        consultationTable.setPlaceholder(new Label("No consultations saved today."));
        consultationTable.setPrefHeight(150);
        Button start = UiUtil.primary("Start prescription");
        start.setOnAction(e -> UiUtil.guard(this::start));
        Button reload = new Button("Reload");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        VBox listCard = UiUtil.card("Today's consultations", new HBox(10, start, reload), consultationTable);

        medicine.setPromptText("Medicine name");
        dose.setPromptText("e.g. 500mg");
        timesPerDay.setPrefWidth(80);
        days.setPrefWidth(90);
        GridPane form = UiUtil.form();
        UiUtil.addRow(form, 0, "Medicine", medicine);
        UiUtil.addRow(form, 1, "Dose", dose);
        UiUtil.addRow(form, 2, "Times per day", timesPerDay);
        UiUtil.addRow(form, 3, "Number of days", days);
        Button add = UiUtil.primary("Add medicine");
        add.setOnAction(e -> UiUtil.guard(this::addMedicine));
        itemTable.getColumns().add(UiUtil.column("Medicine", 200, PrescriptionItem::getMedicineName));
        itemTable.getColumns().add(UiUtil.column("Dose", 100, PrescriptionItem::getDose));
        itemTable.getColumns().add(UiUtil.column("Times per day", 110, (PrescriptionItem i) -> String.valueOf(i.getTimesPerDay())));
        itemTable.getColumns().add(UiUtil.column("Days", 70, (PrescriptionItem i) -> String.valueOf(i.getDays())));
        itemTable.setPlaceholder(new Label("No medicines added."));
        itemTable.setPrefHeight(150);
        instructions.setPromptText("Instructions for the patient (optional)");
        instructions.setPrefRowCount(2);
        Button save = UiUtil.primary("Save prescription");
        save.setOnAction(e -> UiUtil.guard(this::save));
        printBtn.setDisable(true);
        printBtn.setOnAction(e -> UiUtil.guard(this::print));
        patientLabel.getStyleClass().add("card-title");

        formCard = new VBox(14, patientLabel, earlierLabel, UiUtil.card("Medicine", form, add), itemTable, instructions,
                new HBox(10, save, printBtn));
        formCard.getStyleClass().add("card");
        formCard.setDisable(true);

        VBox body = new VBox(14, listCard, formCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        consultationTable.getItems().setAll(controller.getTodaysConsultations());
    }

    private void start() {
        Consultation selected = consultationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new nabz.exception.ValidationException("Please select a consultation from the list.");
        }
        List<Prescription> earlier = controller.startPrescription(selected.getConsultationId());
        patientLabel.setText("Prescription for " + selected.getPatient().getName() + "   (diagnosis: " + selected.getDiagnosis() + ")");
        earlierLabel.setText(earlier.isEmpty() ? "No earlier prescriptions for this patient."
                : "Earlier prescriptions: " + earlier.size() + " (last: " + earlier.get(earlier.size() - 1).getIssuedAt().format(UiUtil.DATE_TIME) + ")");
        itemTable.getItems().setAll(controller.getCurrentPrescription().getItems());
        instructions.setText(controller.getCurrentPrescription().getInstructions());
        savedId = 0;
        printBtn.setDisable(true);
        formCard.setDisable(false);
    }

    private void addMedicine() {
        controller.addMedicine(medicine.getText(), dose.getText(), timesPerDay.getValue(), days.getValue());
        itemTable.getItems().setAll(controller.getCurrentPrescription().getItems());
        medicine.clear();
        dose.clear();
    }

    private void save() {
        savedId = controller.savePrescription(instructions.getText());
        printBtn.setDisable(false);
        UiUtil.info("Saved", "Prescription number " + savedId + " is saved. You can now print or view it.");
        refresh();
    }

    private void print() {
        Document doc = controller.printPrescription(savedId);
        String path = "";
        try {
            File dir = new File("prescriptions");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Cannot create the folder");
            }
            File file = new File(dir, "prescription_" + savedId + ".txt");
            Files.writeString(file.toPath(), doc.getText(), StandardCharsets.UTF_8);
            path = "\n\nA copy is saved in: " + file.getPath();
        } catch (IOException e) {
            path = "\n\n(The text file could not be saved: " + e.getMessage() + ")";
        }
        TextArea text = new TextArea(doc.getText());
        text.setEditable(false);
        text.setPrefRowCount(16);
        text.setPrefColumnCount(60);
        text.setStyle("-fx-font-family: monospace;");
        Alert alert = new Alert(Alert.AlertType.INFORMATION, "", ButtonType.OK);
        alert.setTitle("Prescription");
        alert.setHeaderText("Prescription" + path);
        alert.getDialogPane().setContent(text);
        alert.showAndWait();
    }
}
