package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.AssessmentController;
import nabz.domain.PriorityResult;
import nabz.domain.QueueEntry;
import nabz.domain.Symptom;
import nabz.domain.SymptomAssessment;
import nabz.domain.SymptomEntry;
import nabz.exception.ValidationException;

import java.util.List;

/**
 * Shared screen of the triage nurse. The assess and reassess screens only differ in the patient list,
 * in how a symptom is applied and in how the result is saved (same idea as AssessmentController).
 */
public abstract class AssessmentPane extends UseCasePane {
    protected final AssessmentController controller;
    protected final TableView<QueueEntry> waitingTable = new TableView<>();

    private final Label patientLabel = new Label("No patient selected.");
    private final Label previousLabel = UiUtil.muted("");
    private final ComboBox<Symptom> symptomBox = new ComboBox<>();
    private final Spinner<Integer> severity;
    private final TableView<SymptomEntry> entryTable = new TableView<>();
    private final TextField temperature = new TextField();
    private final TextField bloodPressure = new TextField();
    private final TextField pulse = new TextField();
    private final TextArea note = new TextArea();
    private final Label resultLabel = new Label("Priority not calculated yet.");
    private final Label extraResult = UiUtil.muted("");
    private final Label repeatLabel = new Label();
    private final VBox formCard;

    protected AssessmentPane(String title, String description, AssessmentController controller,
                             int minSeverity, String listTitle, String startText) {
        super(title, description);
        this.controller = controller;
        this.severity = new Spinner<>(minSeverity, 5, Math.max(1, minSeverity));

        waitingTable.getColumns().add(UiUtil.column("Token", 60, (QueueEntry q) -> String.valueOf(q.getTokenNo())));
        waitingTable.getColumns().add(UiUtil.column("Patient", 180, (QueueEntry q) -> q.getPatient().getName()));
        waitingTable.getColumns().add(UiUtil.column("Doctor", 160, (QueueEntry q) -> q.getDoctor().getName()));
        waitingTable.getColumns().add(UiUtil.column("Priority", 120, UiUtil::priorityOf));
        waitingTable.getColumns().add(UiUtil.column("Arrived", 80, (QueueEntry q) -> q.getArrivalTime().format(UiUtil.TIME)));
        waitingTable.setPlaceholder(new Label("Nobody is waiting here."));
        waitingTable.setPrefHeight(190);
        Button reload = new Button("Reload list");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        Button start = UiUtil.primary(startText);
        start.setOnAction(e -> UiUtil.guard(this::start));
        VBox listCard = UiUtil.card(listTitle, new HBox(10, start, reload), waitingTable);

        // symptoms
        severity.setEditable(false);
        severity.setPrefWidth(80);
        Button add = UiUtil.primary("Add / update symptom");
        add.setOnAction(e -> UiUtil.guard(this::addSymptom));
        symptomBox.setPromptText("Choose a symptom");
        symptomBox.setPrefWidth(240);
        entryTable.getColumns().add(UiUtil.column("Symptom", 220, (SymptomEntry e) -> e.getSymptom().getName()));
        entryTable.getColumns().add(UiUtil.column("Severity (1-5)", 110, (SymptomEntry e) -> String.valueOf(e.getSeverity())));
        entryTable.getColumns().add(UiUtil.column("Points", 80, (SymptomEntry e) -> String.valueOf(e.getPoints())));
        entryTable.setPlaceholder(new Label("No symptoms added yet."));
        entryTable.setPrefHeight(150);
        Label sevHelp = UiUtil.muted(minSeverity == 0 ? "Severity 0 removes the symptom." : "1 = mild, 5 = very severe");
        VBox symptomCard = UiUtil.card("Symptoms", new HBox(10, symptomBox, new Label("Severity"), severity, add), sevHelp, entryTable);

        // body checks
        temperature.setPromptText("e.g. 37.5");
        bloodPressure.setPromptText("e.g. 120/80");
        pulse.setPromptText("e.g. 80");
        GridPane checks = UiUtil.form();
        UiUtil.addRow(checks, 0, "Temperature (C)", temperature);
        UiUtil.addRow(checks, 1, "Blood pressure", bloodPressure);
        UiUtil.addRow(checks, 2, "Pulse (per minute)", pulse);
        VBox checkCard = UiUtil.card("Body checks (fill all three, or leave all empty)", checks);

        // result
        Button calc = UiUtil.primary("Calculate priority");
        calc.setOnAction(e -> UiUtil.guard(this::calculate));
        repeatLabel.getStyleClass().add("repeat-warning");
        note.setPromptText("Note for the doctor (optional)");
        note.setPrefRowCount(2);
        Button save = UiUtil.primary("Save");
        save.setOnAction(e -> UiUtil.guard(this::save));
        VBox resultCard = UiUtil.card("Priority", calc, resultLabel, extraResult, repeatLabel, note, new HBox(10, save),
                UiUtil.muted("The score is only a guide for the nurse. It is not a medical diagnosis."));

        formCard = new VBox(14, patientLabel, previousLabel, symptomCard, checkCard, resultCard);
        patientLabel.getStyleClass().add("card-title");
        formCard.setDisable(true);

        VBox body = new VBox(14, listCard, formCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    // ----- the parts that the two screens do in their own way -----
    protected abstract List<QueueEntry> loadWaiting();

    protected abstract void applySymptom(int symptomId, int severity);

    protected abstract QueueEntry saveNow(String note);

    /** Called after a patient is selected. The result is what the controller returned. */
    protected void afterSelect(Object selectResult) {
    }

    protected String extraResultText(PriorityResult result) {
        return "";
    }

    @Override
    public void refresh() {
        waitingTable.getItems().setAll(loadWaiting());
    }

    private void start() {
        QueueEntry selected = waitingTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new ValidationException("Please select a patient from the list.");
        }
        Object result = controller.selectPatient(selected.getQueueEntryId()); // works for both children (polymorphism)
        symptomBox.setItems(FXCollections.observableArrayList(controller.getSymptoms()));
        symptomBox.setValue(null);
        severity.getValueFactory().setValue(Math.max(1, ((SpinnerValueFactory.IntegerSpinnerValueFactory) severity.getValueFactory()).getMin()));
        patientLabel.setText("Patient: " + selected.getPatient().getName() + ", age " + selected.getPatient().getAge()
                + ", " + selected.getPatient().getGender() + "   (token " + selected.getTokenNo() + ")");
        temperature.clear();
        bloodPressure.clear();
        pulse.clear();
        note.clear();
        resultLabel.setText("Priority not calculated yet.");
        UiUtil.styleLevel(resultLabel, null);
        extraResult.setText("");
        repeatLabel.setText("");
        previousLabel.setText("");
        afterSelect(result);
        showEntries();
        formCard.setDisable(false);
    }

    private void addSymptom() {
        Symptom symptom = symptomBox.getValue();
        if (symptom == null) {
            throw new ValidationException("Please choose a symptom.");
        }
        applySymptom(symptom.getSymptomId(), severity.getValue());
        showEntries();
    }

    private void calculate() {
        enterBodyChecksIfAny();
        PriorityResult result = controller.calculatePriority();
        resultLabel.setText("Priority: " + result.getLevel() + "   (score " + result.getScore() + ")");
        UiUtil.styleLevel(resultLabel, result.getLevel());
        extraResult.setText(extraResultText(result));
        SymptomAssessment a = controller.getCurrentAssessment();
        repeatLabel.setText(a.isRepeatSymptom() ? "Repeated symptom from an earlier visit: " + String.join(", ", a.getRepeatedNames()) : "");
    }

    private void save() {
        enterBodyChecksIfAny();
        QueueEntry saved = saveNow(note.getText());
        UiUtil.info("Saved", saved.getPatient().getName() + " is saved with priority "
                + saved.getLatestAssessment().getPriorityLevel() + " (score " + saved.getPriorityScore() + ").\n"
                + "Place in " + saved.getDoctor().getName() + "'s queue: " + saved.getQueuePosition());
        formCard.setDisable(true);
        patientLabel.setText("No patient selected.");
        entryTable.getItems().clear();
        refresh();
    }

    private void enterBodyChecksIfAny() {
        String t = temperature.getText().trim();
        String b = bloodPressure.getText().trim();
        String p = pulse.getText().trim();
        if (t.isEmpty() && b.isEmpty() && p.isEmpty()) {
            return;
        }
        if (t.isEmpty() || b.isEmpty() || p.isEmpty()) {
            throw new ValidationException("Please fill temperature, blood pressure and pulse, or leave all three empty.");
        }
        controller.enterBodyChecks(UiUtil.parseDouble(t, "Temperature"), b, UiUtil.parseInt(p, "Pulse"));
    }

    private void showEntries() {
        entryTable.getItems().setAll(controller.getCurrentAssessment().getSymptomEntries());
    }

    protected void fillBodyChecks(SymptomAssessment previous) {
        if (previous.getTemperature() != null) temperature.setText(String.valueOf(previous.getTemperature()));
        if (previous.getBloodPressure() != null) bloodPressure.setText(previous.getBloodPressure());
        if (previous.getPulse() != null) pulse.setText(String.valueOf(previous.getPulse()));
    }

    protected void setPreviousText(String text) {
        previousLabel.setText(text);
    }
}
