package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.TriageRuleController;
import nabz.domain.PriorityResult;
import nabz.domain.Symptom;
import nabz.domain.TriageRule;
import nabz.exception.ValidationException;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** UC-11 Configure Triage Rules. Events: openTriageRules, editRule, previewScore, saveRules. */
public class TriageRulesPane extends UseCasePane {
    private final TriageRuleController controller;
    private final Set<Integer> changedSymptoms = new HashSet<>();
    private final Set<Integer> changedLevels = new HashSet<>();

    private final TableView<Symptom> symptomTable = new TableView<>();
    private final Spinner<Integer> points = new Spinner<>(0, 100, 1);
    private final TextField newName = new TextField();
    private final Spinner<Integer> newPoints = new Spinner<>(0, 100, 1);

    private final TableView<TriageRule> levelTable = new TableView<>();
    private final Spinner<Integer> minScore = new Spinner<>(0, 5000, 0);
    private final Spinner<Integer> maxScore = new Spinner<>(0, 5000, 0);
    private final Spinner<Integer> maxWait = new Spinner<>(0, 600, 0);

    private final ComboBox<Symptom> sampleSymptom = new ComboBox<>();
    private final Spinner<Integer> sampleSeverity = new Spinner<>(1, 5, 1);
    private final Map<Symptom, Integer> sample = new LinkedHashMap<>();
    private final Label sampleText = UiUtil.muted("Sample is empty.");
    private final Label previewResult = new Label();

    public TriageRulesPane(TriageRuleController controller) {
        super("Configure Triage Rules", "Set the points of each symptom and the score range of each priority level.");
        this.controller = controller;

        // symptom points
        symptomTable.getColumns().add(UiUtil.column("Symptom", 220, (Symptom s) -> s.getName()));
        symptomTable.getColumns().add(UiUtil.column("Points", 80, (Symptom s) -> String.valueOf(s.getPoints())));
        symptomTable.getColumns().add(UiUtil.column("", 130, (Symptom s) -> changedSymptoms.contains(s.getSymptomId()) ? "not saved yet" : ""));
        symptomTable.setPrefHeight(230);
        symptomTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b != null) points.getValueFactory().setValue(b.getPoints());
        });
        points.setPrefWidth(90);
        newPoints.setPrefWidth(90);
        Button change = UiUtil.primary("Change points");
        change.setOnAction(e -> UiUtil.guard(this::changePoints));
        newName.setPromptText("New symptom name");
        Button addSymptom = new Button("Add new symptom");
        addSymptom.setOnAction(e -> UiUtil.guard(this::addSymptom));
        VBox symptomCard = UiUtil.card("Symptom points (score = points x severity)", symptomTable,
                new HBox(10, new Label("Points"), points, change),
                new HBox(10, newName, new Label("Points"), newPoints, addSymptom));

        // levels
        levelTable.getColumns().add(UiUtil.column("Level", 110, (TriageRule r) -> r.getLevelName().name()));
        levelTable.getColumns().add(UiUtil.column("From score", 90, (TriageRule r) -> String.valueOf(r.getMinScore())));
        levelTable.getColumns().add(UiUtil.column("To score", 90, (TriageRule r) -> String.valueOf(r.getMaxScore())));
        levelTable.getColumns().add(UiUtil.column("Max wait (min)", 110, (TriageRule r) -> String.valueOf(r.getMaxWaitMinutes())));
        levelTable.getColumns().add(UiUtil.column("", 120, (TriageRule r) -> changedLevels.contains(r.getRuleId()) ? "not saved yet" : ""));
        levelTable.setPrefHeight(150);
        levelTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b != null) {
                minScore.getValueFactory().setValue(b.getMinScore());
                maxScore.getValueFactory().setValue(b.getMaxScore());
                maxWait.getValueFactory().setValue(b.getMaxWaitMinutes());
            }
        });
        for (Spinner<Integer> s : java.util.List.of(minScore, maxScore, maxWait)) {
            s.setPrefWidth(95);
            s.setEditable(true);
        }
        Button changeLevel = UiUtil.primary("Change level");
        changeLevel.setOnAction(e -> UiUtil.guard(this::changeLevel));
        VBox levelCard = UiUtil.card("Priority levels (ranges must follow each other with no gap)", levelTable,
                new HBox(10, new Label("From"), minScore, new Label("To"), maxScore, new Label("Max wait"), maxWait, changeLevel));

        // preview
        sampleSymptom.setPromptText("Sample symptom");
        sampleSymptom.setPrefWidth(220);
        Button addSample = new Button("Add to sample");
        addSample.setOnAction(e -> UiUtil.guard(this::addSample));
        Button preview = UiUtil.primary("Preview score");
        preview.setOnAction(e -> UiUtil.guard(this::preview));
        Button clear = new Button("Clear sample");
        clear.setOnAction(e -> {
            sample.clear();
            sampleText.setText("Sample is empty.");
            previewResult.setText("");
            UiUtil.styleLevel(previewResult, null);
        });
        VBox previewCard = UiUtil.card("Try the rules on a sample patient", new HBox(10, sampleSymptom, new Label("Severity"), sampleSeverity, addSample),
                sampleText, new HBox(10, preview, clear), previewResult);

        // save
        Button save = UiUtil.primary("Save all changes");
        save.setOnAction(e -> UiUtil.guard(this::saveAll));
        Button discard = new Button("Discard changes");
        discard.setOnAction(e -> UiUtil.guard(this::discard));
        VBox saveCard = UiUtil.card("Save", new HBox(10, save, discard),
                UiUtil.muted("Changes are used for new assessments only. Old scores stay the same."));

        VBox body = new VBox(14, symptomCard, levelCard, previewCard, saveCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        symptomTable.getItems().setAll(controller.openTriageRules());
        levelTable.getItems().setAll(controller.getRules());
        sampleSymptom.setItems(FXCollections.observableArrayList(controller.openTriageRules()));
        symptomTable.refresh();
        levelTable.refresh();
    }

    private void changePoints() {
        Symptom s = symptomTable.getSelectionModel().getSelectedItem();
        if (s == null) {
            throw new ValidationException("Please select a symptom.");
        }
        controller.editRule(s.getSymptomId(), points.getValue());
        changedSymptoms.add(s.getSymptomId());
        symptomTable.refresh();
    }

    private void addSymptom() {
        controller.addSymptom(newName.getText(), newPoints.getValue());
        newName.clear();
        refresh();
    }

    private void changeLevel() {
        TriageRule r = levelTable.getSelectionModel().getSelectedItem();
        if (r == null) {
            throw new ValidationException("Please select a level.");
        }
        controller.editLevel(r.getRuleId(), minScore.getValue(), maxScore.getValue(), maxWait.getValue());
        changedLevels.add(r.getRuleId());
        levelTable.refresh();
    }

    private void addSample() {
        Symptom s = sampleSymptom.getValue();
        if (s == null) {
            throw new ValidationException("Please choose a sample symptom.");
        }
        sample.put(s, sampleSeverity.getValue());
        StringBuilder sb = new StringBuilder("Sample: ");
        sample.forEach((k, v) -> sb.append(k.getName()).append(" (severity ").append(v).append("), "));
        sampleText.setText(sb.substring(0, sb.length() - 2));
    }

    private void preview() {
        PriorityResult r = controller.previewScore(sample);
        previewResult.setText("Level: " + r.getLevel() + "   (score " + r.getScore() + ")");
        UiUtil.styleLevel(previewResult, r.getLevel());
    }

    private void saveAll() {
        controller.saveRules();
        changedSymptoms.clear();
        changedLevels.clear();
        refresh();
        UiUtil.info("Saved", "The triage rules are saved.");
    }

    private void discard() {
        controller.discardChanges();
        changedSymptoms.clear();
        changedLevels.clear();
        refresh();
    }
}
