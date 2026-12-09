package nabz.domain;

import nabz.exception.ValidationException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/** Other clinic staff: pharmacist, lab technician, cleaner, security... The job title tells which one. */
public class SupportStaff extends User {
    private String jobTitle;

    public SupportStaff(int userId, String name, String username, String password, String contactNo, String jobTitle) {
        super(userId, name, username, password, contactNo);
        setJobTitle(jobTitle);
    }

    public final void setJobTitle(String jobTitle) {
        if (jobTitle == null || jobTitle.isBlank() || jobTitle.trim().length() > 30) {
            throw new ValidationException("Job title is required (up to 30 characters).");
        }
        this.jobTitle = jobTitle.trim();
    }

    public String getJobTitle() { return jobTitle; }

    /** For support staff the "working hours" box of Manage Users holds the job title. An empty box keeps the old title. */
    @Override
    public void updateProfile(Specialty specialty, String workingHours) {
        if (workingHours != null && !workingHours.isBlank()) {
            setJobTitle(workingHours);
        }
    }

    @Override
    public String getWorkingHours() { return jobTitle; }

    @Override public String getRole() { return "SUPPORT"; }

    public boolean isPharmacist() { return jobTitle.equalsIgnoreCase("Pharmacist"); }

    /** The pharmacist gets the pharmacy screens. Other support staff only see their duties. */
    @Override public String getScreenKey() { return isPharmacist() ? "PHARMACIST" : "SUPPORT"; }

    @Override public boolean canManageStock() { return isPharmacist(); }

    @Override public boolean canDispense() { return isPharmacist(); }

    @Override public String getDetails() { return jobTitle; }

    /** Six days a week, Sunday off. The shift changes every week (rotation), so the work is shared fairly. */
    @Override
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return Optional.empty();
        }
        boolean morning = rotation % 2 == 0;
        return Optional.of(new DutyPlan(LocalTime.of(morning ? 8 : 14, 0), LocalTime.of(morning ? 14 : 20, 0), jobTitle, null, null));
    }
}
