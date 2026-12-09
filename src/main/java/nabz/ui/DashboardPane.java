package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import nabz.controller.DashboardController;
import nabz.domain.Money;
import nabz.service.DashboardService;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** The admin's first screen: how the clinic is doing right now (visits, money, stock, staff, rooms). */
public class DashboardPane extends UseCasePane {
    private final DashboardController controller;
    private final FlowPane tiles = new FlowPane(12, 12);
    private final BarChart<String, Number> chart;
    private final TableView<DashboardService.DutyLine> dutyTable = new TableView<>();
    private final TableView<DashboardService.LowStock> lowTable = new TableView<>();
    private final Label attention = new Label();
    private final Label updated = new Label();

    public DashboardPane(DashboardController controller) {
        super("Clinic Dashboard", "The state of the whole clinic today. Press Reload to see the newest numbers.");
        this.controller = controller;

        Button reload = UiUtil.primary("Reload");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));
        updated.getStyleClass().add("subheading");

        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setLabel("Rupees");
        chart = new BarChart<>(x, y);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(250);
        chart.setMinWidth(420);
        VBox chartCard = UiUtil.card("Money collected, last 7 days", chart);
        HBox.setHgrow(chartCard, Priority.ALWAYS);

        dutyTable.getColumns().add(UiUtil.column("Staff", 140, (DashboardService.DutyLine d) -> d.staff()));
        dutyTable.getColumns().add(UiUtil.column("Role", 100, (DashboardService.DutyLine d) -> d.role()));
        dutyTable.getColumns().add(UiUtil.column("Duty", 150, (DashboardService.DutyLine d) -> d.duty()));
        dutyTable.getColumns().add(UiUtil.column("Room", 55, (DashboardService.DutyLine d) -> d.room()));
        dutyTable.getColumns().add(UiUtil.column("Time", 95, (DashboardService.DutyLine d) -> d.time()));
        dutyTable.setPlaceholder(new Label("Nobody is on duty at this moment."));
        dutyTable.setPrefHeight(250);
        VBox dutyCard = UiUtil.card("On duty now", dutyTable);
        HBox.setHgrow(dutyCard, Priority.ALWAYS);

        attention.setWrapText(true);
        VBox attentionCard = UiUtil.card("Needs attention", attention);
        HBox.setHgrow(attentionCard, Priority.ALWAYS);

        lowTable.getColumns().add(UiUtil.column("Medicine", 200, (DashboardService.LowStock l) -> l.medicine()));
        lowTable.getColumns().add(UiUtil.column("In stock", 70, (DashboardService.LowStock l) -> String.valueOf(l.stock())));
        lowTable.getColumns().add(UiUtil.column("Reorder at", 80, (DashboardService.LowStock l) -> String.valueOf(l.reorderLevel())));
        lowTable.setPlaceholder(new Label("All medicines are above their reorder level."));
        lowTable.setPrefHeight(150);
        VBox lowCard = UiUtil.card("Low stock medicines", lowTable);
        HBox.setHgrow(lowCard, Priority.ALWAYS);

        VBox body = new VBox(14, new HBox(12, reload, updated), tiles, new HBox(14, chartCard, dutyCard), new HBox(14, attentionCard, lowCard));
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        DashboardService.Snapshot s = controller.openDashboard();
        updated.setText("Updated at " + java.time.LocalTime.now().format(UiUtil.TIME));

        tiles.getChildren().setAll(
                tile(String.valueOf(s.visitsToday()), "Visits today (" + s.completedToday() + " done, " + s.walkInsToday() + " walk-in)"),
                tile(String.valueOf(s.waitingInQueue()), "Patients waiting in the queue"),
                tile(Money.format(s.collectedToday()), "Money collected today"),
                tile(Money.format(s.billedToday()), "Billed today"),
                tile(Money.format(s.unpaidBalance()), "Unpaid balance (" + s.unpaidBills() + " bills)"),
                tile(s.roomsInUseToday() + " / " + s.consultationRoomsActive(), "Consultation rooms in use today"));

        chart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        DateTimeFormatter day = DateTimeFormatter.ofPattern("EEE dd");
        for (DashboardService.DayAmount d : s.collectedLastSevenDays()) {
            series.getData().add(new XYChart.Data<>(d.date().format(day), d.amount()));
        }
        chart.getData().add(series);

        dutyTable.getItems().setAll(s.onDutyNow());
        lowTable.getItems().setAll(s.lowStock());

        List<String> lines = new ArrayList<>();
        if (s.prescriptionsWaiting() > 0) {
            lines.add(s.prescriptionsWaiting() + " prescription(s) are waiting at the pharmacy.");
        }
        if (s.unpaidBills() > 0) {
            lines.add(s.unpaidBills() + " bill(s) are not fully paid (" + Money.format(s.unpaidBalance()) + ").");
        }
        if (!s.lowStock().isEmpty()) {
            lines.add(s.lowStock().size() + " medicine(s) are low: " + s.lowStock().stream().limit(4)
                    .map(DashboardService.LowStock::medicine).collect(Collectors.joining(", ")) + (s.lowStock().size() > 4 ? "..." : ""));
        }
        if (s.coverageGapsThisWeek() > 0) {
            lines.add("The duty roster has " + s.coverageGapsThisWeek() + " gap(s) or is missing. Open Duty Roster.");
        }
        attention.setText(lines.isEmpty() ? "Nothing needs attention right now." : String.join("\n", lines));
        attention.getStyleClass().removeAll("warn-text", "big-result");
        attention.getStyleClass().add(lines.isEmpty() ? "big-result" : "warn-text");
    }

    private static VBox tile(String value, String caption) {
        Label v = new Label(value);
        v.getStyleClass().add("kpi-value");
        Label c = new Label(caption);
        c.getStyleClass().add("kpi-caption");
        c.setWrapText(true);
        VBox box = new VBox(2, v, c);
        box.getStyleClass().add("kpi");
        box.setPrefWidth(190);
        box.setMinHeight(78);
        return box;
    }
}
