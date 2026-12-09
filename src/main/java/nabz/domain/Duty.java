package nabz.domain;

import nabz.exception.ValidationException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/** One duty of one staff member: who, which day, which hours, what work and (maybe) which room. */
public class Duty {
    private final int dutyId;
    private final User staff;
    private final LocalDate date;
    private final LocalTime start;
    private final LocalTime end;
    private final String name;
    private final Room room;
    private final boolean auto;

    public Duty(int dutyId, User staff, LocalDate date, LocalTime start, LocalTime end, String name, Room room, boolean auto) {
        if (staff == null) {
            throw new ValidationException("Please select a staff member.");
        }
        if (date == null) {
            throw new ValidationException("Please choose the date.");
        }
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ValidationException("Duty end time must be after the start time.");
        }
        if (name == null || name.isBlank() || name.trim().length() > 60) {
            throw new ValidationException("Duty name is required (up to 60 characters).");
        }
        this.dutyId = dutyId;
        this.staff = staff;
        this.date = date;
        this.start = start;
        this.end = end;
        this.name = name.trim();
        this.room = room;
        this.auto = auto;
    }

    public boolean overlaps(LocalDate otherDate, LocalTime otherStart, LocalTime otherEnd) {
        return date.equals(otherDate) && start.isBefore(otherEnd) && otherStart.isBefore(end);
    }

    /** True if the duty covers the whole hour that begins at the given time. */
    public boolean covers(LocalDate day, LocalTime hourStart) {
        return date.equals(day) && !start.isAfter(hourStart)
                && end.toSecondOfDay() >= hourStart.toSecondOfDay() + 3600; // numbers, because LocalTime wraps at midnight
    }

    public double getHours() { return Duration.between(start, end).toMinutes() / 60.0; }

    public int getDutyId() { return dutyId; }
    public User getStaff() { return staff; }
    public LocalDate getDate() { return date; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public String getName() { return name; }
    public Room getRoom() { return room; }
    public boolean isAuto() { return auto; }

    @Override
    public String toString() { return staff.getName() + " " + date + " " + start + "-" + end + " " + name; }
}
