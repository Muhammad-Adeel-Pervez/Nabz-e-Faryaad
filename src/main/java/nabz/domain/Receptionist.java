package nabz.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

public class Receptionist extends User {
    private int deskNo;

    public Receptionist(int userId, String name, String username, String password, String contactNo, int deskNo) {
        super(userId, name, username, password, contactNo);
        this.deskNo = deskNo;
    }

    public int getDeskNo() { return deskNo; }
    public void setDeskNo(int deskNo) { this.deskNo = deskNo; }

    @Override
    public String getDetails() { return "Desk " + deskNo; }

    @Override
    public String getRole() { return "RECEPTIONIST"; }

    /** Six days a week, Sunday off. Morning and evening change every week (rotation). */
    @Override
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return Optional.empty();
        }
        boolean morning = rotation % 2 == 0;
        return Optional.of(new DutyPlan(LocalTime.of(morning ? 8 : 14, 0), LocalTime.of(morning ? 14 : 20, 0),
                "Front Desk " + deskNo, null, null));
    }
}
