package nabz.controller;

import nabz.domain.Clinic;
import nabz.domain.ClinicAdmin;
import nabz.domain.Specialty;
import nabz.domain.User;
import nabz.exception.ValidationException;
import nabz.repository.SpecialtyRepository;
import nabz.repository.UserRepository;
import nabz.service.AuditService;
import nabz.service.UserFactory;

import java.util.List;
import java.util.Map;

/** UC-10 Manage Users and Doctors (add, edit, deactivate). */
public class UserManagementController {
    private final UserRepository userRepo;
    private final SpecialtyRepository specialtyRepo;
    private final UserFactory userFactory;
    private final Clinic clinic;
    private final Session session;
    private final AuditService audit;
    private String action;
    private User selectedUser;

    public UserManagementController(UserRepository userRepo, SpecialtyRepository specialtyRepo,
                                    UserFactory userFactory, Clinic clinic, Session session, AuditService audit) {
        this.audit = audit;
        this.userRepo = userRepo;
        this.specialtyRepo = specialtyRepo;
        this.userFactory = userFactory;
        this.clinic = clinic;
        this.session = session;
    }

    public List<User> openUserManagement() {
        session.currentAs(ClinicAdmin.class);
        return userRepo.findAll();
    }

    public List<Specialty> getSpecialties() { return specialtyRepo.findAll(); }

    public java.util.Set<String> getRoles() { return userFactory.getRoles(); }

    /** action is ADD, EDIT, DEACTIVATE or ACTIVATE. For ADD the userId is not used. */
    public User selectAction(String action, int userId) {
        session.currentAs(ClinicAdmin.class);
        if (action == null || !List.of("ADD", "EDIT", "DEACTIVATE", "ACTIVATE").contains(action.toUpperCase())) {
            throw new ValidationException("Please choose what you want to do.");
        }
        this.action = action.toUpperCase();
        this.selectedUser = userRepo.findById(userId);
        if (!"ADD".equals(this.action) && selectedUser == null) {
            throw new ValidationException("Please select a user from the list.");
        }
        return selectedUser;
    }

    public List<User> saveUser(String name, String role, String username, String password,
                               String specialty, String workingHours) {
        session.currentAs(ClinicAdmin.class);
        if (action == null) {
            throw new ValidationException("Please choose what you want to do.");
        }
        Map<String, Runnable> actions = Map.of(
                "ADD", () -> add(name, role, username, password, specialty, workingHours),
                "EDIT", () -> edit(name, username, password, specialty, workingHours),
                "DEACTIVATE", this::deactivate,
                "ACTIVATE", this::activate);
        String done = action;
        String target = selectedUser != null ? selectedUser.getUsername() : username;
        actions.get(action).run();
        audit.record(session.getUser(), "USER_" + done, target + (role == null ? "" : " (" + role + ")"));
        action = null;
        selectedUser = null;
        return userRepo.findAll();
    }

    private void add(String name, String role, String username, String password, String specialty, String hours) {
        if (userRepo.existsByUsername(username)) {
            throw new ValidationException("This username is already used. Please choose another one.");
        }
        User user = userFactory.createUser(role, name, username, password, findSpecialty(role, specialty), hours);
        userRepo.save(user);
        if (clinic != null) {
            clinic.addEmployee(user);
        }
    }

    private void edit(String name, String username, String password, String specialty, String hours) {
        User other = userRepo.findByUsername(username);
        if (other != null && other != selectedUser) {
            throw new ValidationException("This username is already used. Please choose another one.");
        }
        selectedUser.updateDetails(name, username, password);
        selectedUser.updateProfile(findSpecialty(selectedUser.getRole(), specialty), hours);
        userRepo.save(selectedUser);
    }

    private void deactivate() {
        if (selectedUser == session.getUser()) {
            throw new ValidationException("You cannot deactivate your own account.");
        }
        if (selectedUser.hasUpcomingWork()) {
            throw new ValidationException("This doctor still has appointments. Please move them to another doctor first.");
        }
        selectedUser.deactivate();
        userRepo.save(selectedUser);
    }

    private void activate() {
        selectedUser.activate();
        userRepo.save(selectedUser);
    }

    /** Only a doctor needs a specialty. */
    private Specialty findSpecialty(String role, String specialty) {
        if (!"DOCTOR".equalsIgnoreCase(role)) {
            return null;
        }
        Specialty found = specialtyRepo.findByName(specialty);
        if (found == null) {
            throw new ValidationException("Please choose a specialty for the doctor.");
        }
        return found;
    }
}
