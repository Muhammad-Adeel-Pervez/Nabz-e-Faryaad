package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

public class ClinicAdmin extends User {
    public ClinicAdmin(int userId, String name, String username, String password, String contactNo) {
        super(userId, name, username, password, contactNo);
    }

    @Override
    public String getRole() { return "ADMIN"; }

    @Override
    public boolean canManageStock() { return true; }

    /** Office hours: Monday to Friday, 09:00 to 17:00. */
    @Override
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        return weekend ? Optional.empty()
                : Optional.of(new DutyPlan(LocalTime.of(9, 0), LocalTime.of(17, 0), "Administration", null, null));
    }

    /** Creator: the admin generates reports. */
    public AnalyticalReport createReport(String type, LocalDate from, LocalDate to) {
        if (type == null || type.isBlank()) {
            throw new ValidationException("Please choose a report type.");
        }
        if (from == null || to == null) {
            throw new ValidationException("Please choose both dates.");
        }
        if (to.isBefore(from)) {
            throw new ValidationException("The end date cannot be before the start date.");
        }
        return new AnalyticalReport(IdGenerator.next("report"), type, from, to, LocalDateTime.now(), this);
    }
}
