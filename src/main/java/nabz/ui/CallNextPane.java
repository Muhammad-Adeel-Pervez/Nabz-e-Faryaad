package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.QueueController;
import nabz.domain.Patient;
import nabz.domain.QueueEntry;
import nabz.domain.SymptomAssessment;
import nabz.domain.SymptomEntry;

/** UC-7 Call Next Patient. Events: viewQueue, callNextPatient. */
public class CallNextPane extends UseCasePane {
    private final QueueController controller;
    private final int doctorId;
    private final TableView<QueueEntry> table = new TableView<>();
    private final Label patientTitle = new Label("No patient called yet.");
    private final Label details = new Label();
    private final Label levelLabel = new Label();
    private final Label repeatLabel = new Label();

    public CallNextPane(QueueController controller, int doctorId) {
        super("Call Next Patient", "See your waiting patients in priority order and call the next one.");
        this.controller = controller;
        this.doctorId = doctorId;

        table.getColumns().add(UiUtil.column("Position", 70, (QueueEntry q) -> String.valueOf(q.getQueuePosition())));
        table.getColumns().add(UiUtil.column("Token", 60, (QueueEntry q) -> String.valueOf(q.getTokenNo())));
        table.getColumns().add(UiUtil.column("Patient", 190, (QueueEntry q) -> q.getPatient().getName()));
        table.getColumns().add(UiUtil.column("Age", 50, (QueueEntry q) -> String.valueOf(q.getPatient().getAge())));
        table.getColumns().add(UiUtil.column("Priority", 130, UiUtil::priorityOf));
        table.getColumns().add(UiUtil.column("Arrived", 80, (QueueEntry q) -> q.getArrivalTime().format(UiUtil.TIME)));
        table.getColumns().add(UiUtil.column("Moved to front?", 145, (QueueEntry q) -> q.hasOverride() ? "Emergency" : ""));
        table.setPlaceholder(new Label("No patients are waiting for you."));
        table.setPrefHeight(230);

        Button call = UiUtil.primary("Call next patient");
        call.setOnAction(e -> UiUtil.guard(this::callNext));
        Button reload = new Button("Reload queue");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        VBox queueCard = UiUtil.card("My queue", new HBox(10, call, reload), table);

        patientTitle.getStyleClass().add("card-title");
        repeatLabel.getStyleClass().add("repeat-warning");
        details.setWrapText(true);
        VBox patientCard = UiUtil.card("Current patient", patientTitle, levelLabel, details, repeatLabel,
                UiUtil.muted("When you finish, open Record Consultation to save the visit."));

        VBox body = new VBox(14, queueCard, patientCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.viewQueue(doctorId));
    }

    private void callNext() {
        QueueEntry entry = controller.callNextPatient();
        showPatient(entry);
        refresh();
    }

    private void showPatient(QueueEntry entry) {
        Patient p = entry.getPatient();
        patientTitle.setText(p.getName() + ", age " + p.getAge() + ", " + p.getGender() + "   (token " + entry.getTokenNo() + ")");
        SymptomAssessment a = entry.getLatestAssessment();
        StringBuilder sb = new StringBuilder("Phone: " + p.getPhone() + "\n");
        if (a == null) {
            levelLabel.setText("Not assessed");
            UiUtil.styleLevel(levelLabel, null);
            sb.append("The triage nurse has not assessed this patient.");
            repeatLabel.setText("");
        } else {
            levelLabel.setText("Priority: " + a.getPriorityLevel() + " (score " + a.getPriorityScore() + ")");
            UiUtil.styleLevel(levelLabel, a.getPriorityLevel());
            sb.append("Symptoms:\n");
            for (SymptomEntry s : a.getSymptomEntries()) {
                sb.append("   ").append(s.getSymptom().getName()).append("  (severity ").append(s.getSeverity()).append(")\n");
            }
            if (a.getTemperature() != null) {
                sb.append("Temperature ").append(a.getTemperature()).append(" C,  blood pressure ").append(a.getBloodPressure())
                        .append(",  pulse ").append(a.getPulse()).append("\n");
            }
            if (a.getNote() != null && !a.getNote().isBlank()) {
                sb.append("Nurse note: ").append(a.getNote()).append("\n");
            }
            repeatLabel.setText(a.isRepeatSymptom() ? "Repeated symptom: this patient had a similar symptom in an earlier visit." : "");
        }
        if (entry.hasOverride()) {
            sb.append("EMERGENCY: moved to front. Reason: ").append(entry.getOverride().getReason()).append("\n");
        }
        sb.append("Earlier visits: ").append(p.getHistory().size());
        details.setText(sb.toString());
    }
}
