package nabz.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import nabz.controller.UserManagementController;
import nabz.domain.Specialty;
import nabz.domain.User;
import nabz.exception.ValidationException;

/** UC-10 Manage Users and Doctors. Events: openUserManagement, selectAction, saveUser. */
public class ManageUsersPane extends UseCasePane {
    private final UserManagementController controller;
    private final TableView<User> table = new TableView<>();
    private final TextField name = new TextField();
    private final ComboBox<String> role = new ComboBox<>();
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final ComboBox<Specialty> specialty = new ComboBox<>();
    private final TextField hours = new TextField();
    private final Label formTitle = new Label();
    private final VBox formCard;
    private final Button toggleBtn = new Button("Deactivate selected");

    public ManageUsersPane(UserManagementController controller) {
        super("Manage Users and Doctors", "Add staff, change their details, or stop an account from being used.");
        this.controller = controller;

        table.getColumns().add(UiUtil.column("Name", 190, (User u) -> u.getName()));
        table.getColumns().add(UiUtil.column("Username", 110, (User u) -> u.getUsername()));
        table.getColumns().add(UiUtil.column("Role", 120, (User u) -> u.getRole()));
        table.getColumns().add(UiUtil.column("Details", 430, (User u) -> u.getDetails()));
        table.getColumns().add(UiUtil.column("Status", 80, (User u) -> u.isActive() ? "Active" : "Inactive"));
        table.setPlaceholder(new Label("No users."));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) ->
                toggleBtn.setText(b != null && !b.isActive() ? "Activate selected" : "Deactivate selected"));

        Button add = UiUtil.primary("Add user");
        add.setOnAction(e -> UiUtil.guard(this::addUser));
        Button edit = new Button("Edit selected");
        edit.setOnAction(e -> UiUtil.guard(this::editUser));
        toggleBtn.setOnAction(e -> UiUtil.guard(this::toggleActive));
        VBox listCard = UiUtil.card("All users", new HBox(10, add, edit, toggleBtn), table);

        formTitle.getStyleClass().add("card-title");
        password.setPromptText("At least 6 characters, letters and numbers");
        hours.setPromptText("MON,TUE,WED,THU,FRI 09:00-17:00");
        role.valueProperty().addListener((o, a, b) -> {
            boolean doctor = "DOCTOR".equals(b);
            boolean support = "SUPPORT".equals(b);
            specialty.setDisable(!doctor);
            hours.setDisable(!doctor && !support);
            // support staff use this field for the job title (for example Pharmacist)
            hours.setPromptText(support ? "Pharmacist, Lab Technician, Cleaner..." : "MON,TUE,WED,THU,FRI 09:00-17:00");
            if (support) {
                hours.clear();
            } else if (doctor && !hours.getText().contains(":")) {
                hours.setText("MON,TUE,WED,THU,FRI 09:00-17:00");
            }
        });
        GridPane form = UiUtil.form();
        UiUtil.addRow(form, 0, "Name", name);
        UiUtil.addRow(form, 1, "Role", role);
        UiUtil.addRow(form, 2, "Username", username);
        UiUtil.addRow(form, 3, "Password", password);
        UiUtil.addRow(form, 4, "Specialty (doctor)", specialty);
        UiUtil.addRow(form, 5, "Hours (doctor) / Job title (support)", hours);
        Button save = UiUtil.primary("Save");
        save.setOnAction(e -> UiUtil.guard(this::save));
        Button cancel = new Button("Cancel");
        cancel.setOnAction(e -> hideForm());
        formCard = new VBox(10, formTitle, form, new HBox(10, save, cancel));
        formCard.getStyleClass().add("card");
        formCard.setVisible(false);
        formCard.setManaged(false);

        VBox body = new VBox(14, listCard, formCard);
        body.setPadding(new Insets(0));
        setBody(body);
    }

    @Override
    public void refresh() {
        table.getItems().setAll(controller.openUserManagement());
        specialty.setItems(FXCollections.observableArrayList(controller.getSpecialties()));
        role.setItems(FXCollections.observableArrayList(controller.getRoles()));
    }

    private void addUser() {
        controller.selectAction("ADD", 0);
        name.clear();
        username.clear();
        password.clear();
        hours.setText("MON,TUE,WED,THU,FRI 09:00-17:00");
        specialty.setValue(null);
        role.setDisable(false);
        role.setValue("RECEPTIONIST");
        showForm("Add a new user");
    }

    private void editUser() {
        User selected = requireSelection();
        controller.selectAction("EDIT", selected.getUserId());
        name.setText(selected.getName());
        username.setText(selected.getUsername());
        password.clear();
        role.setValue(selected.getRole());
        role.setDisable(true);
        specialty.setValue(selected.getSpecialty() == null ? null : specialty.getItems().stream()
                .filter(s -> s.getSpecialtyId() == selected.getSpecialty().getSpecialtyId()).findFirst().orElse(null));
        hours.setText(selected.getWorkingHours());
        showForm("Edit " + selected.getName() + "   (leave the password empty to keep the old one)");
    }

    private void toggleActive() {
        User selected = requireSelection();
        boolean deactivate = selected.isActive();
        if (deactivate && !UiUtil.confirm("Deactivate", "Deactivate " + selected.getName() + "? This user will not be able to log in.")) {
            return;
        }
        controller.selectAction(deactivate ? "DEACTIVATE" : "ACTIVATE", selected.getUserId());
        controller.saveUser(null, null, null, null, null, null);
        refresh();
    }

    private void save() {
        Specialty sp = specialty.getValue();
        controller.saveUser(name.getText(), role.getValue(), username.getText(), password.getText(),
                sp == null ? null : sp.getName(), hours.isDisabled() ? null : hours.getText());
        hideForm();
        refresh();
        UiUtil.info("Saved", "The user is saved.");
    }

    private User requireSelection() {
        User selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            throw new ValidationException("Please select a user from the list.");
        }
        return selected;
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
