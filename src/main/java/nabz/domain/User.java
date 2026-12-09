package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Parent of all staff roles (Abstraction, Inheritance, Polymorphism).
 * Data is private and changed only through methods (Encapsulation).
 */
public abstract class User {
    private final int userId;
    private String name;
    private String username;
    private String passwordHash;
    private String contactNo;
    private boolean active = true;

    protected User(int userId, String name, String username, String password, String contactNo) {
        this.userId = userId;
        this.contactNo = contactNo;
        setNameAndUsername(name, username);
        checkPasswordStrength(password);
        this.passwordHash = PasswordHasher.hash(password);
    }

    /** Each role gives its own name: ADMIN, NURSE, RECEPTIONIST or DOCTOR. */
    public abstract String getRole();

    /** Only doctors have a profile. Other roles do nothing, so no instanceof is needed. */
    public void updateProfile(Specialty specialty, String workingHours) {
    }

    public boolean verifyPassword(String password) {
        return password != null && PasswordHasher.hash(password).equals(passwordHash);
    }

    /** A blank password means: keep the old one. */
    public void updateDetails(String name, String username, String password) {
        boolean newPassword = password != null && !password.isBlank();
        if (newPassword) {
            checkPasswordStrength(password);
        }
        setNameAndUsername(name, username);
        if (newPassword) {
            this.passwordHash = PasswordHasher.hash(password);
        }
    }

    /** Short text for lists. Each role gives its own details. */
    public String getDetails() {
        return "";
    }

    /** Only a doctor has a specialty and working hours. */
    public Specialty getSpecialty() {
        return null;
    }

    public String getWorkingHours() {
        return "";
    }

    /** Where the user works today (for example a doctor's room). Empty when not known. Roles can override it. */
    public String getLocationToday() {
        return "";
    }

    /** The normal duty of this user on a day, or empty on a day off. The roster generator calls it. Roles override it. */
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        return Optional.empty();
    }

    /** Which set of screens this user gets. Normally the role; a role can give a more exact key (for example the pharmacist). */
    public String getScreenKey() {
        return getRole();
    }

    /** True if the user may add medicines and change the pharmacy stock. */
    public boolean canManageStock() {
        return false;
    }

    /** True if the user may give medicines to patients (dispense). */
    public boolean canDispense() {
        return false;
    }

    /** Doctors follow their own working schedule, so the admin cannot add extra duties to them by hand. */
    public boolean allowsManualDuty() {
        return true;
    }

    /** Doctors can have appointments that are not finished. Other roles never do. */
    public boolean hasUpcomingWork() {
        return false;
    }

    public void activate() { this.active = true; }

    public void deactivate() { this.active = false; }

    public static void checkPasswordStrength(String password) {
        boolean ok = password != null && password.length() >= 6
                && password.chars().anyMatch(Character::isLetter)
                && password.chars().anyMatch(Character::isDigit);
        if (!ok) {
            throw new ValidationException("Password must be at least 6 characters with a letter and a number.");
        }
    }

    private void setNameAndUsername(String name, String username) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name is required.");
        }
        if (username == null || username.isBlank() || username.contains(" ")) {
            throw new ValidationException("Username is required and cannot have spaces.");
        }
        this.name = name.trim();
        this.username = username.trim();
    }

    // Used by the repository to put back the saved hash.
    public void restorePasswordHash(String hash) { this.passwordHash = hash; }
    public String getPasswordHash() { return passwordHash; }

    public int getUserId() { return userId; }
    public String getName() { return name; }
    public String getUsername() { return username; }
    public String getContactNo() { return contactNo; }
    public void setContactNo(String contactNo) { this.contactNo = contactNo; }
    public boolean isActive() { return active; }

    @Override
    public String toString() { return name; }
}
