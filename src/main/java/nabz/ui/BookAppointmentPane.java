package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.BookingController;
import nabz.domain.Doctor;
import nabz.domain.Patient;
import nabz.domain.Specialty;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** UC-1 Book Appointment. Events: searchPatient, getAvailableSlots, bookAppointment (plus register and walk-in). */
public class BookAppointmentPane extends UseCasePane {
    private record SlotRow(Doctor doctor, LocalTime time, boolean suggested) {
    }

    private final BookingController controller;
    private Patient patient;

    private final TextField searchField = new TextField();
    private final Label patientLabel = new Label("No patient selected.");
    private final VBox registerBox;
    private final TextField regName = new TextField();
    private final TextField regAge = new TextField();
    private final ComboBox<String> regGender = new ComboBox<>(FXCollections.observableArrayList("Male", "Female", "Other"));
    private final TextField regPhone = new TextField();
    private final TextField regAddress = new TextField();

    private final ComboBox<Specialty> specialtyBox = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker(LocalDate.now());
    private final TableView<SlotRow> slotTable = new TableView<>();
    private final Label slotInfo = UiUtil.muted("Choose a specialty and a date, then click Show free slots.");

    public BookAppointmentPane(BookingController controller) {
        super("Book Appointment", "Find the patient, choose a doctor and a free time, and book.");
        this.controller = controller;

        // 1. patient
        searchField.setPromptText("Name, phone number or patient ID");
        searchField.setPrefWidth(300);
        Button searchBtn = UiUtil.primary("Search patient");
        searchBtn.setOnAction(e -> UiUtil.guard(this::searchPatient));
        searchField.setOnAction(e -> searchBtn.fire());
        patientLabel.getStyleClass().add("card-title");

        regGender.getSelectionModel().selectFirst();
        GridPane regForm = UiUtil.form();
        UiUtil.addRow(regForm, 0, "Name", regName);
        UiUtil.addRow(regForm, 1, "Age", regAge);
        UiUtil.addRow(regForm, 2, "Gender", regGender);
        UiUtil.addRow(regForm, 3, "Phone", regPhone);
        UiUtil.addRow(regForm, 4, "Address", regAddress);
        Button registerBtn = UiUtil.primary("Register new patient");
        registerBtn.setOnAction(e -> UiUtil.guard(this::registerPatient));
        registerBox = new VBox(8, UiUtil.muted("Patient not found. Fill in the form to add a new patient."), regForm, registerBtn);
        registerBox.setVisible(false);
        registerBox.setManaged(false);
        VBox patientCard = UiUtil.card("1. Patient", new HBox(10, searchField, searchBtn), patientLabel, registerBox);

        // 2. slots
        specialtyBox.setPromptText("Specialty");
        specialtyBox.setPrefWidth(220);
        datePicker.setDayCellFactory(p -> new DateCell() {
            @Override
            public void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setDisable(empty || item.isBefore(LocalDate.now()));
            }
        });
        Button showBtn = UiUtil.primary("Show free slots");
        showBtn.setOnAction(e -> UiUtil.guard(this::showSlots));
        slotTable.getColumns().add(UiUtil.column("Doctor", 220, (SlotRow r) -> r.doctor().getName()));
        slotTable.getColumns().add(UiUtil.column("Time", 100, (SlotRow r) -> r.time().format(UiUtil.TIME)));
        slotTable.getColumns().add(UiUtil.column("Note", 260, (SlotRow r) -> r.suggested() ? "Suggested (least busy doctor)" : ""));
        slotTable.setPlaceholder(new Label("No slots to show."));
        VBox slotCard = UiUtil.card("2. Doctor and time", new HBox(10, specialtyBox, datePicker, showBtn), slotInfo, slotTable);

        // 3. book
        Button bookBtn = UiUtil.primary("Book appointment");
        bookBtn.setOnAction(e -> UiUtil.guard(this::book));
        Button walkInBtn = new Button("Book as walk-in (today, now)");
        walkInBtn.setOnAction(e -> UiUtil.guard(this::bookWalkIn));
        VBox bookCard = UiUtil.card("3. Confirm", UiUtil.muted("Select a row in the table above, then book. "
                + "A walk-in is for a patient who has no appointment and is at the clinic now."), new HBox(10, bookBtn, walkInBtn));

        VBox body = new VBox(14, patientCard, slotCard, bookCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        Specialty selected = specialtyBox.getValue();
        List<Specialty> list = controller.getSpecialties();
        specialtyBox.setItems(FXCollections.observableArrayList(list));
        if (selected != null) {
            specialtyBox.getItems().stream().filter(s -> s.getSpecialtyId() == selected.getSpecialtyId())
                    .findFirst().ifPresent(specialtyBox::setValue);
        } else if (!list.isEmpty()) {
            specialtyBox.setValue(list.get(0));
        }
    }

    private void searchPatient() {
        Patient found = controller.searchPatient(searchField.getText());
        if (found == null) {
            patient = null;
            patientLabel.setText("No patient found.");
            registerBox.setVisible(true);
            registerBox.setManaged(true);
            regName.setText(searchField.getText().matches(".*\\d.*") ? "" : searchField.getText().trim());
            regPhone.setText(searchField.getText().matches("[0-9+\\- ]{7,20}") ? searchField.getText().trim() : "");
        } else {
            selectPatient(found);
        }
    }

    private void registerPatient() {
        Patient created = controller.registerPatient(regName.getText(), UiUtil.parseInt(regAge.getText(), "Age"),
                regGender.getValue(), regPhone.getText(), regAddress.getText());
        selectPatient(created);
        regName.clear();
        regAge.clear();
        regPhone.clear();
        regAddress.clear();
        UiUtil.info("Patient added", created.getName() + " was added. You can now choose a doctor and a time.");
    }

    private void selectPatient(Patient p) {
        patient = p;
        patientLabel.setText("Selected: " + p.getName() + ", age " + p.getAge() + ", " + p.getGender() + ", " + p.getPhone());
        registerBox.setVisible(false);
        registerBox.setManaged(false);
    }

    private void showSlots() {
        String specialty = specialtyBox.getValue() == null ? "" : specialtyBox.getValue().getName();
        Map<Doctor, List<LocalTime>> slots = controller.getAvailableSlots(specialty, datePicker.getValue());
        Doctor suggested = controller.getSuggestedDoctor();
        slotTable.getItems().clear();
        slots.forEach((doctor, times) -> times.forEach(t -> slotTable.getItems().add(new SlotRow(doctor, t, doctor == suggested))));
        slotInfo.setText(slots.isEmpty() ? "No free slots on this date. Try another date or specialty."
                : slotTable.getItems().size() + " free slots. The suggested doctor has the most free time.");
    }

    private void book() {
        SlotRow row = requireSlot();
        int number = controller.bookAppointment(requirePatient().getPatientId(), row.doctor().getUserId(),
                datePicker.getValue(), row.time());
        UiUtil.info("Appointment booked", "Appointment number: " + number + "\nPatient: " + patient.getName()
                + "\nDoctor: " + row.doctor().getName()
                + (row.doctor().getRoomLabel(datePicker.getValue()).isEmpty() ? "" : " (" + row.doctor().getRoomLabel(datePicker.getValue()) + ")")
                + "\nDate: " + datePicker.getValue() + "\nTime: " + row.time().format(UiUtil.TIME));
        showSlots();
    }

    private void bookWalkIn() {
        SlotRow row = requireSlot();
        int number = controller.bookWalkIn(requirePatient().getPatientId(), row.doctor().getUserId());
        UiUtil.info("Walk-in booked", "Appointment number: " + number + "\nPatient: " + patient.getName()
                + "\nDoctor: " + row.doctor().getName() + "\n\nNow go to Check In Patient to put the patient in the queue.");
    }

    private Patient requirePatient() {
        if (patient == null) {
            throw new nabz.exception.ValidationException("Please search and select a patient first.");
        }
        return patient;
    }

    private SlotRow requireSlot() {
        SlotRow row = slotTable.getSelectionModel().getSelectedItem();
        if (row == null) {
            throw new nabz.exception.ValidationException("Please select a doctor and a time from the table.");
        }
        return row;
    }
}
