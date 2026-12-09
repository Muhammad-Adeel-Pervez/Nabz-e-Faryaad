package nabz.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

public class TriageNurse extends User {
    private String shift;

    public TriageNurse(int userId, String name, String username, String password, String contactNo, String shift) {
        super(userId, name, username, password, contactNo);
        this.shift = shift;
    }

    public String getShift() { return shift; }
    public void setShift(String shift) { this.shift = shift; }

    @Override
    public String getDetails() { return "Shift: " + shift; }

    @Override
    public String getRole() { return "NURSE"; }

    /** The nurse works the shift saved in the profile (Morning or Evening), six days a week, in a triage room. */
    @Override
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return Optional.empty();
        }
        boolean evening = shift != null && shift.trim().toLowerCase().startsWith("even");
        return Optional.of(new DutyPlan(LocalTime.of(evening ? 14 : 8, 0), LocalTime.of(evening ? 20 : 14, 0),
                "Triage Station", null, RoomType.TRIAGE));
    }
}
