package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.RoomController;
import nabz.domain.Doctor;
import nabz.domain.Room;
import nabz.domain.RoomAssignment;
import nabz.domain.RoomType;
import nabz.exception.ValidationException;
import nabz.service.RoomAllocator;

import java.util.List;

/** Clinic management: rooms of the clinic and the room number of every doctor for every working day. */
public class RoomsPane extends UseCasePane {
    private final RoomController controller;
    private final TableView<Room> roomTable = new TableView<>();
    private final TableView<Doctor> doctorTable = new TableView<>();
    private final ComboBox<String> dayBox = new ComboBox<>();
    private final Label problems = new Label();

    private final TextField roomNo = new TextField();
    private final TextField roomName = new TextField();
    private final ComboBox<RoomType> roomType = new ComboBox<>();
    private final TextField floor = new TextField("0");
    private final Label formTitle = new Label();
    private final VBox formCard;
    private Room editing;
    private final Button toggleBtn = new Button("Deactivate selected");

    public RoomsPane(RoomController controller) {
        super("Rooms and Doctor Allocation", "Manage the rooms of the clinic and give every doctor a room number for each working day.");
        this.controller = controller;

        roomTable.getColumns().add(UiUtil.column("Room", 70, (Room r) -> r.getRoomNo()));
        roomTable.getColumns().add(UiUtil.column("Name", 230, (Room r) -> r.getName()));
        roomTable.getColumns().add(UiUtil.column("Type", 110, (Room r) -> r.getType().toString()));
        roomTable.getColumns().add(UiUtil.column("Floor", 60, (Room r) -> String.valueOf(r.getFloor())));
        roomTable.getColumns().add(UiUtil.column("Doctor-days", 100, (Room r) -> String.valueOf(r.getAssignments().size())));
        roomTable.getColumns().add(UiUtil.column("Status", 80, (Room r) -> r.isActive() ? "Active" : "Inactive"));
        roomTable.setPlaceholder(new Label("No rooms."));
        roomTable.setPrefHeight(200);
        roomTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) ->
                toggleBtn.setText(b != null && !b.isActive() ? "Activate selected" : "Deactivate selected"));

        Button add = UiUtil.primary("Add room");
        add.setOnAction(e -> UiUtil.guard(this::addRoom));
        Button edit = new Button("Edit selected");
        edit.setOnAction(e -> UiUtil.guard(this::editRoom));
        toggleBtn.setOnAction(e -> UiUtil.guard(this::toggleRoom));
        VBox roomCard = UiUtil.card("Rooms", new HBox(10, add, edit, toggleBtn), roomTable);

        roomType.setItems(FXCollections.observableArrayList(RoomType.values()));
        GridPane form = UiUtil.form();
        UiUtil.addRow(form, 0, "Room number", roomNo);
        UiUtil.addRow(form, 1, "Name", roomName);
        UiUtil.addRow(form, 2, "Type", roomType);
        UiUtil.addRow(form, 3, "Floor", floor);
        Button save = UiUtil.primary("Save");
        save.setOnAction(e -> UiUtil.guard(this::saveRoom));
        Button cancel = new Button("Cancel");
        cancel.setOnAction(e -> hideForm());
        formTitle.getStyleClass().add("card-title");
        formCard = new VBox(10, formTitle, form, new HBox(10, save, cancel));
        formCard.getStyleClass().add("card");
        formCard.setVisible(false);
        formCard.setManaged(false);

        doctorTable.getColumns().add(UiUtil.column("Doctor", 170, (Doctor d) -> d.getName()));
        doctorTable.getColumns().add(UiUtil.column("Specialty", 120, (Doctor d) -> d.getSpecialty() == null ? "" : d.getSpecialty().getName()));
        doctorTable.getColumns().add(UiUtil.column("Shift", 100, (Doctor d) -> d.getShiftStart() + "-" + d.getShiftEnd()));
        for (String day : RoomAssignment.DAY_CODES) {
            doctorTable.getColumns().add(UiUtil.column(day, 62, (Doctor d) -> cell(d, day)));
        }
        doctorTable.setPlaceholder(new Label("No active doctors."));
        doctorTable.setPrefHeight(220);

        dayBox.setItems(FXCollections.observableArrayList(RoomAssignment.DAY_CODES));
        dayBox.setValue("MON");
        Button auto = UiUtil.primary("Auto-allocate all doctors");
        auto.setOnAction(e -> UiUtil.guard(this::autoAllocate));
        Button assignDay = new Button("Give selected room (this day)");
        assignDay.setOnAction(e -> UiUtil.guard(this::assignDay));
        Button assignAll = new Button("Give selected room (all working days)");
        assignAll.setOnAction(e -> UiUtil.guard(this::assignAll));
        Button remove = new Button("Remove room (this day)");
        remove.setOnAction(e -> UiUtil.guard(this::removeDay));
        HBox actions = new HBox(10, new Label("Day:"), dayBox, assignDay, assignAll, remove);
        VBox allocCard = UiUtil.card("Doctor room allocation", new HBox(10, auto), doctorTable, actions,
                UiUtil.muted("Select a doctor here and a room in the Rooms list above, then use the buttons. "
                        + "'-' means the doctor has no room yet on a working day; 'off' means a day off."));

        problems.setWrapText(true);
        VBox checkCard = UiUtil.card("Allocation check", problems);

        VBox body = new VBox(14, roomCard, formCard, allocCard, checkCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    private static String cell(Doctor d, String day) {
        if (!d.getWorkingDays().contains(day)) {
            return "off";
        }
        RoomAssignment a = d.getRoomAssignment(day);
        return a == null ? "-" : a.getRoom().getRoomNo();
    }

    @Override
    public void refresh() {
        Room selectedRoom = roomTable.getSelectionModel().getSelectedItem();
        Doctor selectedDoctor = doctorTable.getSelectionModel().getSelectedItem();
        roomTable.getItems().setAll(controller.openRoomManagement());
        doctorTable.getItems().setAll(controller.getDoctors());
        reselect(roomTable, selectedRoom == null ? -1 : selectedRoom.getRoomId(), true);
        reselect(doctorTable, selectedDoctor == null ? -1 : selectedDoctor.getUserId(), false);
        List<String> list = controller.checkAllocation();
        problems.setText(list.isEmpty() ? "No problems. Every doctor has a room on every working day and no room is double booked."
                : String.join("\n", list));
        problems.getStyleClass().removeAll("warn-text", "big-result");
        problems.getStyleClass().add(list.isEmpty() ? "big-result" : "warn-text");
    }

    private void reselect(TableView<?> table, int id, boolean room) {
        for (int i = 0; i < table.getItems().size(); i++) {
            Object o = table.getItems().get(i);
            int itemId = room ? ((Room) o).getRoomId() : ((Doctor) o).getUserId();
            if (itemId == id) {
                table.getSelectionModel().select(i);
                return;
            }
        }
    }

    private void autoAllocate() {
        RoomAllocator.Result result = controller.autoAllocate();
        refresh();
        String text = result.assigned() + " room(s) were given.";
        if (!result.problems().isEmpty()) {
            text += "\n\nCould not give:\n" + String.join("\n", result.problems());
        }
        UiUtil.info("Auto-allocation", text);
    }

    private void assignDay() {
        controller.assignRoom(requireRoom(), requireDoctor(), dayBox.getValue());
        refresh();
    }

    private void assignAll() {
        List<String> failed = controller.assignRoomAllDays(requireRoom(), requireDoctor());
        refresh();
        if (!failed.isEmpty()) {
            UiUtil.info("Some days were not given", String.join("\n", failed));
        }
    }

    private void removeDay() {
        controller.removeRoom(requireDoctor(), dayBox.getValue());
        refresh();
    }

    private void addRoom() {
        editing = null;
        roomNo.clear();
        roomName.clear();
        roomType.setValue(RoomType.CONSULTATION);
        floor.setText("1");
        showForm("Add a new room");
    }

    private void editRoom() {
        editing = requireRoom();
        roomNo.setText(editing.getRoomNo());
        roomName.setText(editing.getName());
        roomType.setValue(editing.getType());
        floor.setText(String.valueOf(editing.getFloor()));
        showForm("Edit room " + editing.getRoomNo());
    }

    private void saveRoom() {
        int floorNo = UiUtil.parseInt(floor.getText(), "Floor");
        if (editing == null) {
            controller.addRoom(roomNo.getText(), roomName.getText(), roomType.getValue(), floorNo);
        } else {
            controller.editRoom(editing, roomNo.getText(), roomName.getText(), roomType.getValue(), floorNo);
        }
        hideForm();
        refresh();
    }

    private void toggleRoom() {
        Room room = requireRoom();
        controller.toggleRoom(room);
        refresh();
    }

    private Room requireRoom() {
        Room r = roomTable.getSelectionModel().getSelectedItem();
        if (r == null) {
            throw new ValidationException("Please select a room from the Rooms list.");
        }
        return r;
    }

    private Doctor requireDoctor() {
        Doctor d = doctorTable.getSelectionModel().getSelectedItem();
        if (d == null) {
            throw new ValidationException("Please select a doctor from the allocation table.");
        }
        return d;
    }

    private void showForm(String title) {
        formTitle.setText(title);
        formCard.setVisible(true);
        formCard.setManaged(true);
    }

    private void hideForm() {
        formCard.setVisible(false);
        formCard.setManaged(false);
    }
}
