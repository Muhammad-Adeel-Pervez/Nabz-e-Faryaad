package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.BillingController;
import nabz.domain.*;
import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Reception desk: make the bill of a finished visit and take the payment. */
public class BillingPane extends UseCasePane {
    private final BillingController controller;
    private final DatePicker datePicker = new DatePicker(LocalDate.now());
    private final TableView<Appointment> visitTable = new TableView<>();
    private final TextField discount = new TextField("0");
    private final CheckBox withoutMedicines = new CheckBox("Bill without medicines");
    private final TableView<Invoice> invoiceTable = new TableView<>();
    private final TextField amount = new TextField();
    private final ComboBox<PaymentMethod> method = new ComboBox<>(FXCollections.observableArrayList(PaymentMethod.values()));

    public BillingPane(BillingController controller) {
        super("Billing and Payments", "Make the bill of a finished visit (consultation fee + medicines given by the pharmacy) and take the payment.");
        this.controller = controller;

        Button reload = new Button("Show day");
        reload.setOnAction(e -> UiUtil.guard(this::refresh));

        visitTable.getColumns().add(UiUtil.column("Time", 65, (Appointment a) -> a.getScheduledTime().format(UiUtil.TIME)));
        visitTable.getColumns().add(UiUtil.column("Patient", 170, (Appointment a) -> a.getPatient().getName()));
        visitTable.getColumns().add(UiUtil.column("Doctor", 160, (Appointment a) -> a.getDoctor().getName()));
        visitTable.getColumns().add(UiUtil.column("Consultation fee", 130, (Appointment a) -> {
            long fee = controller.getConsultationFee(a);
            return fee < 0 ? "Not set" : Money.format(fee);
        }));
        visitTable.getColumns().add(UiUtil.column("Medicines", 150, (Appointment a) -> controller.getMedicineStatus(a)));
        visitTable.setPlaceholder(new Label("No finished visits waiting for a bill on this day."));
        visitTable.setPrefHeight(190);

        discount.setPrefWidth(60);
        Button create = UiUtil.primary("Create bill");
        create.setOnAction(e -> UiUtil.guard(this::createBill));
        HBox createRow = new HBox(10, new Label("Discount %"), discount, withoutMedicines, create);
        VBox visitCard = UiUtil.card("Visits waiting for a bill", new HBox(10, new Label("Day"), datePicker, reload), visitTable, createRow,
                UiUtil.muted("A visit appears here after the doctor finished it. Discount is at most " + nabz.service.BillingService.MAX_DISCOUNT_PERCENT + " percent."));

        invoiceTable.getColumns().add(UiUtil.column("Bill", 90, (Invoice i) -> i.getInvoiceNo()));
        invoiceTable.getColumns().add(UiUtil.column("Patient", 170, (Invoice i) -> i.getAppointment().getPatient().getName()));
        invoiceTable.getColumns().add(UiUtil.column("Total", 100, (Invoice i) -> Money.format(i.getTotal())));
        invoiceTable.getColumns().add(UiUtil.column("Paid", 100, (Invoice i) -> Money.format(i.getPaid())));
        invoiceTable.getColumns().add(UiUtil.column("Balance", 100, (Invoice i) -> Money.format(i.getBalance())));
        invoiceTable.getColumns().add(UiUtil.column("Status", 100, (Invoice i) -> i.getStatus().toString()));
        invoiceTable.setPlaceholder(new Label("No bills on this day."));
        invoiceTable.setPrefHeight(190);
        invoiceTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) ->
                amount.setText(b == null || b.getBalance() == 0 ? "" : String.valueOf(b.getBalance())));

        amount.setPrefWidth(110);
        method.setValue(PaymentMethod.CASH);
        Button pay = UiUtil.primary("Record payment");
        pay.setOnAction(e -> UiUtil.guard(this::recordPayment));
        Button show = new Button("Show bill");
        show.setOnAction(e -> UiUtil.guard(this::showBill));
        Button cancel = new Button("Cancel bill");
        cancel.setOnAction(e -> UiUtil.guard(this::cancelBill));
        HBox payRow = new HBox(10, new Label("Amount (Rs)"), amount, method, pay, show, cancel);
        VBox invoiceCard = UiUtil.card("Bills of this day", invoiceTable, payRow,
                UiUtil.muted("A bill can be paid in parts. A bill that has payments cannot be cancelled."));

        VBox body = new VBox(14, visitCard, invoiceCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        LocalDate day = datePicker.getValue() == null ? LocalDate.now() : datePicker.getValue();
        Invoice selected = invoiceTable.getSelectionModel().getSelectedItem();
        visitTable.getItems().setAll(controller.openBilling(day));
        invoiceTable.getItems().setAll(controller.getInvoices(day));
        visitTable.refresh();
        if (selected != null) {
            invoiceTable.getItems().stream().filter(i -> i.getInvoiceId() == selected.getInvoiceId()).findFirst()
                    .ifPresent(i -> invoiceTable.getSelectionModel().select(i));
        }
    }

    private void createBill() {
        Appointment visit = visitTable.getSelectionModel().getSelectedItem();
        if (visit == null) {
            throw new ValidationException("Please select a visit from the list.");
        }
        int percent = UiUtil.parseInt(discount.getText(), "Discount");
        Invoice invoice = controller.createInvoice(visit, percent, withoutMedicines.isSelected());
        discount.setText("0");
        withoutMedicines.setSelected(false);
        refresh();
        invoiceTable.getItems().stream().filter(i -> i.getInvoiceId() == invoice.getInvoiceId()).findFirst()
                .ifPresent(i -> invoiceTable.getSelectionModel().select(i));
        UiUtil.info("Bill made", "Bill " + invoice.getInvoiceNo() + " for " + Money.format(invoice.getTotal()) + " is ready. Take the payment below.");
    }

    private Invoice requireInvoice() {
        Invoice i = invoiceTable.getSelectionModel().getSelectedItem();
        if (i == null) {
            throw new ValidationException("Please select a bill from the list.");
        }
        return i;
    }

    private void recordPayment() {
        Invoice invoice = requireInvoice();
        long rupees = UiUtil.parseInt(amount.getText(), "Amount");
        controller.recordPayment(invoice, rupees, method.getValue());
        refresh();
        Invoice now = invoice;
        UiUtil.info("Payment saved", now.getBalance() == 0 ? "The bill is fully paid." : "Balance to pay: " + Money.format(now.getBalance()));
    }

    private void cancelBill() {
        Invoice invoice = requireInvoice();
        if (UiUtil.confirm("Cancel bill", "Cancel bill " + invoice.getInvoiceNo() + "? This cannot be undone.")) {
            controller.cancelInvoice(invoice);
            refresh();
        }
    }

    private void showBill() {
        Document doc = controller.getReceipt(requireInvoice());
        TextArea area = new TextArea(doc.getText());
        area.setEditable(false);
        area.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");
        area.setPrefSize(640, 360);
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Bill");
        alert.setHeaderText(null);
        alert.getDialogPane().setContent(area);
        alert.setResizable(true);
        alert.showAndWait();
    }
}
