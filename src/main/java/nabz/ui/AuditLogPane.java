package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.AuditController;
import nabz.domain.AuditEntry;

import java.time.LocalDate;

/** The admin reads who did which important action and when. The log cannot be changed from the program. */
public class AuditLogPane extends UseCasePane {
    private final AuditController controller;
    private final DatePicker from = new DatePicker(LocalDate.now().minusDays(6));
    private final DatePicker to = new DatePicker(LocalDate.now());
    private final TextField filter = new TextField();
    private final TableView<AuditEntry> table = new TableView<>();
    private final Label count = new Label();

    public AuditLogPane(AuditController controller) {
        super("Audit Log", "A record of important actions: logins, bills, payments, medicines, stock, rooms, duties and user changes.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Time", 150, (AuditEntry e) -> e.getLoggedAt().format(UiUtil.DATE_TIME)));
        table.getColumns().add(UiUtil.column("User", 110, (AuditEntry e) -> e.getUsername() == null ? "" : e.getUsername()));
        table.getColumns().add(UiUtil.column("Action", 170, (AuditEntry e) -> e.getAction()));
        table.getColumns().add(UiUtil.column("Details", 430, (AuditEntry e) -> e.getDetails() == null ? "" : e.getDetails()));
        table.setPlaceholder(new Label("No actions in this period."));
        table.setPrefHeight(420);

        filter.setPromptText("Search user, action or details");
        filter.setPrefWidth(240);
        Button show = UiUtil.primary("Show");
        show.setOnAction(e -> UiUtil.guard(this::refresh));
        VBox card = UiUtil.card("Actions", new HBox(10, new Label("From"), from, new Label("To"), to, filter, show), count, table);
        VBox body = new VBox(card);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.search(from.getValue(), to.getValue(), filter.getText()));
        int n = table.getItems().size();
        count.setText(n + " action(s)" + (n >= AuditController.MAX_ROWS ? " (only the newest " + AuditController.MAX_ROWS + " are shown)" : ""));
    }
}
