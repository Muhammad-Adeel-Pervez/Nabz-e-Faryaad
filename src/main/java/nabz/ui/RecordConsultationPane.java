package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.ConsultationController;
import nabz.domain.Appointment;
import nabz.domain.Consultation;
import nabz.domain.SymptomEntry;

import java.util.List;

/** UC-8 Record Consultation. Events: openConsultation, saveConsultation. */
public class RecordConsultationPane extends UseCasePane {
    private final ConsultationController controller;
    private final Label currentLabel = new Label();
    private final Label symptomLabel = new Label();
    private final TableView<Consultation> historyTable = new TableView<>();
    private final TextArea findings = new TextArea();
    private final TextField diagnosis = new TextField();
    private final TextArea notes = new TextArea();
    private final DatePicker followUp = new DatePicker();
    private final VBox formCard;
    private Appointment opened;

    public RecordConsultationPane(ConsultationController controller) {
        super("Record Consultation", "Write the findings, the diagnosis and the notes of the visit.");
        this.controller = controller;

        currentLabel.getStyleClass().add("card-title");
        Button open = UiUtil.primary("Open consultation");
        open.setOnAction(e -> UiUtil.guard(this::open));
        Button reload = new Button("Reload");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        VBox currentCard = UiUtil.card("Patient in consultation", currentLabel, new HBox(10, open, reload));

        historyTable.getColumns().add(UiUtil.column("Date", 140, (Consultation c) -> c.getEndTime().format(UiUtil.DATE_TIME)));
        historyTable.getColumns().add(UiUtil.column("Diagnosis", 200, Consultation::getDiagnosis));
        historyTable.getColumns().add(UiUtil.column("Doctor", 150, (Consultation c) -> c.getAppointment().getDoctor().getName()));
        historyTable.getColumns().add(UiUtil.column("Notes", 300, (Consultation c) -> c.getNotes() == null ? "" : c.getNotes()));
        historyTable.setPlaceholder(new Label("No earlier visits."));
        historyTable.setPrefHeight(130);
        symptomLabel.setWrapText(true);
        VBox infoCard = UiUtil.card("Patient information", symptomLabel, new Label("Earlier visits:"), historyTable);

        findings.setPrefRowCount(3);
        findings.setWrapText(true);
        notes.setPrefRowCount(3);
        notes.setWrapText(true);
        diagnosis.setPromptText("Required");
        GridPane form = UiUtil.form();
        UiUtil.addRow(form, 0, "Findings", findings);
        UiUtil.addRow(form, 1, "Diagnosis *", diagnosis);
        UiUtil.addRow(form, 2, "Notes", notes);
        UiUtil.addRow(form, 3, "Follow up date", followUp);
        Button save = UiUtil.primary("Save consultation");
        save.setOnAction(e -> UiUtil.guard(this::save));
        formCard = new VBox(14, infoCard, UiUtil.card("Consultation", form, new HBox(10, save)));
        formCard.setDisable(true);

        VBox body = new VBox(14, currentCard, formCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        opened = controller.getMyActiveAppointment();
        if (opened == null) {
            currentLabel.setText("No patient is in consultation. Use Call Next Patient first.");
        } else {
            currentLabel.setText(opened.getPatient().getName() + ", age " + opened.getPatient().getAge()
                    + "   (appointment " + opened.getAppointmentId() + ")");
        }
    }

    private void open() {
        refresh();
        if (opened == null) {
            throw new nabz.exception.ValidationException("No patient is in consultation. Use Call Next Patient first.");
        }
        List<Consultation> history = controller.openConsultation(opened.getAppointmentId());
        historyTable.getItems().setAll(history);
        StringBuilder sb = new StringBuilder("Today's symptoms: ");
        List<SymptomEntry> symptoms = controller.getTodaysSymptoms();
        if (symptoms.isEmpty()) {
            sb.append("none recorded");
        }
        for (int i = 0; i < symptoms.size(); i++) {
            sb.append(i > 0 ? ", " : "").append(symptoms.get(i).getSymptom().getName()).append(" (").append(symptoms.get(i).getSeverity()).append(")");
        }
        symptomLabel.setText(sb.toString());
        formCard.setDisable(false);
    }

    private void save() {
        Consultation c = controller.saveConsultation(findings.getText(), diagnosis.getText(), notes.getText(), followUp.getValue());
        UiUtil.info("Saved", "The consultation of " + c.getPatient().getName() + " is saved and the visit is completed.\n"
                + "You can write a prescription in the Write Prescription tab, or call the next patient.");
        findings.clear();
        diagnosis.clear();
        notes.clear();
        followUp.setValue(null);
        formCard.setDisable(true);
        refresh();
    }
}
