package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.AnalyticsController;
import nabz.domain.Doctor;

import java.io.File;
import java.time.LocalDate;
import java.util.Map;

/** UC-12 View Analytics Reports. Events: openAnalytics, generateReport, exportReport. */
public class AnalyticsPane extends UseCasePane {
    private static final String ALL_DOCTORS = "All doctors";

    private final AnalyticsController controller;
    private final ComboBox<String> typeBox = new ComboBox<>();
    private final DatePicker from = new DatePicker(LocalDate.now().minusDays(7));
    private final DatePicker to = new DatePicker(LocalDate.now());
    private final ComboBox<Object> doctorBox = new ComboBox<>();
    private final ComboBox<String> formatBox = new ComboBox<>();

    private final Label total = bigNumber();
    private final Label busiest = bigNumber();
    private final Label averageWait = bigNumber();
    private final Label overrides = bigNumber();
    private final VBox totalBox, busiestBox, waitBox, overrideBox;

    private final BarChart<String, Number> hourChart = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final LineChart<String, Number> trendChart = new LineChart<>(new CategoryAxis(), new NumberAxis());
    private final BarChart<String, Number> doctorChart = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final VBox hourCard, trendCard, doctorCard;
    private final Label emptyNote = UiUtil.muted("");
    private boolean generated;

    public AnalyticsPane(AnalyticsController controller) {
        super("View Analytics Reports", "See the busy hours, the waiting times and the work of each doctor.");
        this.controller = controller;

        from.setPrefWidth(140);
        to.setPrefWidth(140);
        typeBox.setPrefWidth(190);
        doctorBox.setPrefWidth(190);
        Button generate = UiUtil.primary("Generate report");
        generate.setOnAction(e -> UiUtil.guard(this::generate));
        VBox filterCard = UiUtil.card("Report", new HBox(10, new Label("Type"), typeBox, new Label("From"), from, new Label("To"), to,
                new Label("Doctor"), doctorBox, generate));

        totalBox = numberBox("Patients", total);
        busiestBox = numberBox("Busiest hour", busiest);
        waitBox = numberBox("Average wait (min)", averageWait);
        overrideBox = numberBox("Emergency overrides", overrides);
        HBox numbers = new HBox(14, totalBox, busiestBox, waitBox, overrideBox);

        setupChart(hourChart, "Hour of the day", "Patients");
        setupChart(trendChart, "Day", "Minutes");
        setupChart(doctorChart, "Doctor", "Patients");
        hourCard = UiUtil.card("Patients by hour", hourChart);
        trendCard = UiUtil.card("Average wait for each day", trendChart);
        doctorCard = UiUtil.card("Patients for each doctor", doctorChart);

        formatBox.setPrefWidth(100);
        Button export = new Button("Export report");
        export.setOnAction(e -> UiUtil.guard(this::export));
        VBox exportCard = UiUtil.card("Export", new HBox(10, new Label("Format"), formatBox, export),
                UiUtil.muted("The file is saved in the 'reports' folder next to the program."));

        VBox body = new VBox(14, filterCard, emptyNote, numbers, hourCard, trendCard, doctorCard, exportCard);
        body.setPadding(new Insets(0));
        setBody(body);
        showParts("none");
    }

    @Override
    public void refresh() {
        String type = typeBox.getValue();
        typeBox.setItems(FXCollections.observableArrayList(controller.openAnalytics()));
        typeBox.setValue(type == null ? typeBox.getItems().get(0) : type);
        Object doctor = doctorBox.getValue();
        doctorBox.getItems().setAll(ALL_DOCTORS);
        doctorBox.getItems().addAll(controller.getDoctors());
        doctorBox.setValue(doctor == null ? ALL_DOCTORS : doctor);
        if (formatBox.getItems().isEmpty()) {
            formatBox.setItems(FXCollections.observableArrayList(controller.getAvailableFormats()));
            formatBox.setValue(formatBox.getItems().get(0));
        }
    }

    @SuppressWarnings("unchecked")
    private void generate() {
        int doctorId = doctorBox.getValue() instanceof Doctor d ? d.getUserId() : 0;
        Map<String, Object> s = controller.generateReport(typeBox.getValue(), from.getValue(), to.getValue(), doctorId);
        generated = true;
        total.setText(String.valueOf(s.get("totalPatients")));
        busiest.setText(String.valueOf(s.get("busiestHour")));
        averageWait.setText(String.valueOf(s.get("averageWaitTime")));
        overrides.setText(String.valueOf(s.get("overrideCount")));

        hourChart.getData().clear();
        XYChart.Series<String, Number> hours = new XYChart.Series<>();
        ((Map<Integer, Integer>) s.get("busiestHours")).forEach((h, n) -> hours.getData().add(new XYChart.Data<>(String.format("%02d:00", h), n)));
        hourChart.getData().add(hours);

        trendChart.getData().clear();
        XYChart.Series<String, Number> trend = new XYChart.Series<>();
        ((Map<LocalDate, Double>) s.get("waitTrend")).forEach((d, w) -> trend.getData().add(new XYChart.Data<>(d.toString(), w)));
        trendChart.getData().add(trend);

        doctorChart.getData().clear();
        XYChart.Series<String, Number> perDoctor = new XYChart.Series<>();
        ((Map<String, Integer>) s.get("patientsPerDoctor")).forEach((d, n) -> perDoctor.getData().add(new XYChart.Data<>(d, n)));
        doctorChart.getData().add(perDoctor);

        emptyNote.setText((int) s.get("totalPatients") == 0 ? "No patients were found for these dates." : "");
        showParts(typeBox.getValue());
    }

    private void export() {
        if (!generated) {
            throw new nabz.exception.ValidationException("Please generate a report first.");
        }
        File file = controller.exportReport(formatBox.getValue());
        UiUtil.info("Exported", "The report is saved as:\n" + file.getAbsolutePath());
    }

    /** Shows only the parts that belong to the chosen report type. */
    private void showParts(String type) {
        boolean full = "Full Summary".equals(type);
        setVisible(totalBox, !"none".equals(type));
        setVisible(busiestBox, full || "Busiest Hours".equals(type));
        setVisible(waitBox, full || "Average Wait Time".equals(type));
        setVisible(overrideBox, full || "Emergency Overrides".equals(type));
        setVisible(hourCard, full || "Busiest Hours".equals(type));
        setVisible(trendCard, full || "Average Wait Time".equals(type));
        setVisible(doctorCard, full || "Doctor Load".equals(type));
    }

    private static void setVisible(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private static Label bigNumber() {
        Label l = new Label("-");
        l.getStyleClass().add("big-result");
        return l;
    }

    private static VBox numberBox(String title, Label value) {
        Label t = new Label(title);
        t.getStyleClass().add("subheading");
        VBox box = new VBox(4, t, value);
        box.getStyleClass().add("card");
        box.setMinWidth(180);
        return box;
    }

    private static void setupChart(XYChart<String, Number> chart, String xTitle, String yTitle) {
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setPrefHeight(260);
        chart.getXAxis().setLabel(xTitle);
        chart.getYAxis().setLabel(yTitle);
    }
}
