package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.PharmacyController;
import nabz.domain.Money;
import nabz.domain.Medicine;
import nabz.domain.StockMovement;
import nabz.exception.ValidationException;

/** Pharmacy stock: medicines, prices, stock level, restocking, write-offs and the history of every change. */
public class MedicineStockPane extends UseCasePane {
    private enum Mode { ADD, RESTOCK, WRITE_OFF, EDIT }

    private final PharmacyController controller;
    private final TableView<Medicine> table = new TableView<>();
    private final TableView<StockMovement> history = new TableView<>();
    private final Label lowSummary = new Label();

    private final TextField name = new TextField();
    private final TextField price = new TextField();
    private final TextField quantity = new TextField();
    private final TextField reorder = new TextField();
    private final TextField note = new TextField();
    private final Label formTitle = new Label();
    private final Label nameLabel = new Label("Name");
    private final Label priceLabel = new Label("Price per unit (Rs)");
    private final Label quantityLabel = new Label("Quantity");
    private final Label reorderLabel = new Label("Reorder level");
    private final Label noteLabel = new Label("Note / reason");
    private final VBox formCard;
    private final Button toggle = new Button("Switch on/off");
    private final Button edit = new Button("Edit name and price");
    private Mode mode;

    public MedicineStockPane(PharmacyController controller) {
        super("Medicine Stock", "The medicines of the clinic pharmacy. Stock goes down when medicines are given and every change is saved in the history.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Medicine", 230, (Medicine m) -> m.getName()));
        table.getColumns().add(UiUtil.column("Price", 80, (Medicine m) -> Money.format(m.getUnitPrice())));
        table.getColumns().add(UiUtil.column("In stock", 80, (Medicine m) -> String.valueOf(m.getStock())));
        table.getColumns().add(UiUtil.column("Reorder at", 90, (Medicine m) -> String.valueOf(m.getReorderLevel())));
        table.getColumns().add(UiUtil.column("Status", 110, (Medicine m) -> !m.isActive() ? "Switched off" : m.isLow() ? "LOW STOCK" : "OK"));
        table.setPlaceholder(new Label("No medicines yet."));
        table.setPrefHeight(250);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showHistory());

        Button add = UiUtil.primary("Add new medicine");
        add.setOnAction(e -> UiUtil.guard(() -> openForm(Mode.ADD)));
        Button restock = new Button("Restock");
        restock.setOnAction(e -> UiUtil.guard(() -> openForm(Mode.RESTOCK)));
        Button writeOff = new Button("Write off (expired / damaged)");
        writeOff.setOnAction(e -> UiUtil.guard(() -> openForm(Mode.WRITE_OFF)));
        edit.setOnAction(e -> UiUtil.guard(() -> openForm(Mode.EDIT)));
        toggle.setOnAction(e -> UiUtil.guard(this::toggleActive));
        boolean admin = controller.canEditPrices();
        edit.setVisible(admin);
        edit.setManaged(admin);
        toggle.setVisible(admin);
        toggle.setManaged(admin);
        lowSummary.setWrapText(true);
        VBox listCard = UiUtil.card("Medicines", lowSummary, new HBox(10, add, restock, writeOff, edit, toggle), table);

        GridPane form = UiUtil.form();
        form.add(nameLabel, 0, 0);
        form.add(name, 1, 0);
        form.add(priceLabel, 0, 1);
        form.add(price, 1, 1);
        form.add(quantityLabel, 0, 2);
        form.add(quantity, 1, 2);
        form.add(reorderLabel, 0, 3);
        form.add(reorder, 1, 3);
        form.add(noteLabel, 0, 4);
        form.add(note, 1, 4);
        Button save = UiUtil.primary("Save");
        save.setOnAction(e -> UiUtil.guard(this::save));
        Button cancel = new Button("Cancel");
        cancel.setOnAction(e -> hideForm());
        formTitle.getStyleClass().add("card-title");
        formCard = new VBox(10, formTitle, form, new HBox(10, save, cancel));
        formCard.getStyleClass().add("card");
        hideForm();

        history.getColumns().add(UiUtil.column("When", 140, (StockMovement m) -> m.getMovedAt().format(UiUtil.DATE_TIME)));
        history.getColumns().add(UiUtil.column("Change", 70, (StockMovement m) -> (m.getQuantityChange() > 0 ? "+" : "") + m.getQuantityChange()));
        history.getColumns().add(UiUtil.column("Reason", 100, (StockMovement m) -> m.getReason().name()));
        history.getColumns().add(UiUtil.column("Note", 220, (StockMovement m) -> m.getNote() == null ? "" : m.getNote()));
        history.getColumns().add(UiUtil.column("By", 140, (StockMovement m) -> m.getUser().getName()));
        history.setPlaceholder(new Label("Select a medicine to see its history."));
        history.setPrefHeight(190);
        VBox historyCard = UiUtil.card("History of the selected medicine", history);

        VBox body = new VBox(14, listCard, formCard, historyCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        Medicine selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(controller.openStock());
        if (selected != null) {
            table.getItems().stream().filter(m -> m.getMedicineId() == selected.getMedicineId()).findFirst()
                    .ifPresent(m -> table.getSelectionModel().select(m));
        }
        long low = table.getItems().stream().filter(m -> m.isActive() && m.isLow()).count();
        lowSummary.setText(low == 0 ? "All medicines are above their reorder level."
                : low + " medicine(s) are at or below the reorder level. Please order more.");
        lowSummary.getStyleClass().removeAll("warn-text", "big-result");
        lowSummary.getStyleClass().add(low == 0 ? "big-result" : "warn-text");
        showHistory();
    }

    private void showHistory() {
        history.getItems().setAll(controller.getHistory(table.getSelectionModel().getSelectedItem()));
    }

    private Medicine requireMedicine() {
        Medicine m = table.getSelectionModel().getSelectedItem();
        if (m == null) {
            throw new ValidationException("Please select a medicine from the list.");
        }
        return m;
    }

    private void openForm(Mode newMode) {
        Medicine m = newMode == Mode.ADD ? null : requireMedicine();
        mode = newMode;
        name.clear();
        price.clear();
        quantity.clear();
        reorder.clear();
        note.clear();
        switch (newMode) {
            case ADD -> {
                formTitle.setText("Add a new medicine");
                quantityLabel.setText("Opening stock");
                reorder.setText("20");
                show(true, true, true, true, false);
            }
            case RESTOCK -> {
                formTitle.setText("Restock " + m.getName());
                quantityLabel.setText("Quantity received");
                note.setText("Delivery");
                show(false, false, true, false, true);
            }
            case WRITE_OFF -> {
                formTitle.setText("Write off " + m.getName() + " (now " + m.getStock() + " in stock)");
                quantityLabel.setText("Quantity to remove");
                noteLabel.setText("Reason (required)");
                show(false, false, true, false, true);
            }
            case EDIT -> {
                formTitle.setText("Edit " + m.getName());
                name.setText(m.getName());
                price.setText(String.valueOf(m.getUnitPrice()));
                reorder.setText(String.valueOf(m.getReorderLevel()));
                show(true, true, false, true, false);
            }
        }
        if (newMode != Mode.WRITE_OFF) {
            noteLabel.setText("Note");
        }
        formCard.setVisible(true);
        formCard.setManaged(true);
    }

    private void show(boolean n, boolean p, boolean q, boolean r, boolean t) {
        set(n, nameLabel, name);
        set(p, priceLabel, price);
        set(q, quantityLabel, quantity);
        set(r, reorderLabel, reorder);
        set(t, noteLabel, note);
    }

    private static void set(boolean visible, Node... nodes) {
        for (Node node : nodes) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void hideForm() {
        formCard.setVisible(false);
        formCard.setManaged(false);
    }

    private void save() {
        switch (mode) {
            case ADD -> controller.addMedicine(name.getText(), UiUtil.parseInt(price.getText(), "Price"),
                    UiUtil.parseInt(quantity.getText(), "Opening stock"), UiUtil.parseInt(reorder.getText(), "Reorder level"));
            case RESTOCK -> controller.restock(requireMedicine(), UiUtil.parseInt(quantity.getText(), "Quantity"), note.getText());
            case WRITE_OFF -> controller.writeOff(requireMedicine(), UiUtil.parseInt(quantity.getText(), "Quantity"), note.getText());
            case EDIT -> controller.editMedicine(requireMedicine(), name.getText(), UiUtil.parseInt(price.getText(), "Price"),
                    UiUtil.parseInt(reorder.getText(), "Reorder level"));
        }
        hideForm();
        refresh();
    }

    private void toggleActive() {
        controller.toggleActive(requireMedicine());
        refresh();
    }
}
