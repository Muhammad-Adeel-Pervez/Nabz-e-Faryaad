package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.DutyRepository;
import nabz.repository.RoomRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.util.*;

/**
 * Makes and checks the duty roster of the clinic (Pure Fabrication).
 * Rules: duties of the past are never changed; one person has no two duties at the same time;
 * nobody works more than 48 hours in a week; every hour of the opening time needs a doctor, a nurse and a receptionist.
 */
public class RosterService {
    public static final double MAX_WEEK_HOURS = 48;
    private static final List<String> COVERED_ROLES = List.of("DOCTOR", "NURSE", "RECEPTIONIST");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE dd MMM");

    /** What a roster generation did. */
    public record Result(int created, int removed, List<String> notes) {
    }

    private final DutyRepository dutyRepo;
    private final RoomRepository roomRepo;
    private final LocalTime open;
    private final LocalTime close;

    public RosterService(DutyRepository dutyRepo, RoomRepository roomRepo, LocalTime open, LocalTime close) {
        this.dutyRepo = dutyRepo;
        this.roomRepo = roomRepo;
        this.open = open;
        this.close = close;
    }

    public static LocalDate weekStart(LocalDate any) {
        return any.with(DayOfWeek.MONDAY);
    }

    /**
     * Makes the automatic duties of one week for the given staff. Old automatic duties of that week are replaced,
     * duties added by hand are kept, and days before today are not touched.
     */
    public Result generateWeek(LocalDate anyDayOfWeek, List<User> staff) {
        LocalDate monday = weekStart(anyDayOfWeek);
        LocalDate sunday = monday.plusDays(6);
        LocalDate today = LocalDate.now();
        List<String> notes = new ArrayList<>();
        if (sunday.isBefore(today)) {
            throw new ValidationException("This week is already over. Past duties cannot be changed.");
        }
        int removed = 0;
        for (Duty d : dutyRepo.findBetween(monday, sunday)) {
            if (d.isAuto() && !d.getDate().isBefore(today)) {
                dutyRepo.delete(d.getDutyId());
                removed++;
            }
        }
        List<User> active = new ArrayList<>();
        for (User u : staff) {
            if (u.isActive()) {
                active.add(u);
            }
        }
        active.sort(Comparator.comparing(User::getRole).thenComparingInt(User::getUserId));
        int week = monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        Map<String, Integer> indexInRole = new HashMap<>();
        int created = 0;
        for (User user : active) {
            int rotation = week + indexInRole.merge(user.getRole(), 1, Integer::sum);
            for (int i = 0; i < 7; i++) {
                LocalDate date = monday.plusDays(i);
                if (date.isBefore(today)) {
                    continue;
                }
                Optional<DutyPlan> plan = user.planDuty(date, rotation);
                if (plan.isEmpty()) {
                    continue;
                }
                DutyPlan p = plan.get();
                if (hasOverlap(user, date, p.start(), p.end())) {
                    notes.add(user.getName() + " already has a duty on " + date.format(DAY) + " (kept as it is).");
                    continue;
                }
                Room room = p.room() != null ? p.room() : findStationRoom(p.stationType());
                if (room == null && p.stationType() == RoomType.CONSULTATION) {
                    notes.add(user.getName() + " has no room on " + date.format(DAY) + " (use Rooms and Doctor Allocation).");
                }
                dutyRepo.save(new Duty(IdGenerator.next("duty"), user, date, p.start(), p.end(), p.name(), room, true));
                created++;
            }
        }
        return new Result(created, removed, notes);
    }

    /** Adds one duty by hand. Doctors follow their own schedule, so they cannot get a manual duty. */
    public Duty addManual(User staff, LocalDate date, LocalTime start, LocalTime end, String name, Room room) {
        if (staff == null) {
            throw new ValidationException("Please select a staff member.");
        }
        if (!staff.isActive()) {
            throw new ValidationException(staff.getName() + " is not active.");
        }
        if (!staff.allowsManualDuty()) {
            throw new ValidationException(staff.getName() + " follows the working schedule set in Manage Users and Doctors.");
        }
        if (date == null || date.isBefore(LocalDate.now())) {
            throw new ValidationException("Choose today or a later date. Past duties cannot be added.");
        }
        Duty duty = new Duty(IdGenerator.next("duty"), staff, date, start, end, name, room, false);
        if (room != null && !room.isActive()) {
            throw new ValidationException("Room " + room.getRoomNo() + " is not active.");
        }
        if (start.isBefore(open) || end.isAfter(close)) {
            throw new ValidationException("A duty must be inside the clinic hours (" + open + "-" + close + ").");
        }
        if (hasOverlap(staff, date, start, end)) {
            throw new ValidationException(staff.getName() + " already has a duty at this time on " + date.format(DAY) + ".");
        }
        double hours = weeklyHours(staff.getUserId(), date) + duty.getHours();
        if (hours > MAX_WEEK_HOURS) {
            throw new ValidationException("This would make " + String.format("%.1f", hours) + " hours in the week. The limit is "
                    + (int) MAX_WEEK_HOURS + " hours.");
        }
        dutyRepo.save(duty);
        return duty;
    }

    public void remove(Duty duty) {
        if (duty == null) {
            throw new ValidationException("Please select a duty from the list.");
        }
        if (duty.getDate().isBefore(LocalDate.now())) {
            throw new ValidationException("Past duties cannot be removed.");
        }
        dutyRepo.delete(duty.getDutyId());
    }

    public double weeklyHours(int staffId, LocalDate anyDayOfWeek) {
        LocalDate monday = weekStart(anyDayOfWeek);
        double sum = 0;
        for (Duty d : dutyRepo.findByStaffBetween(staffId, monday, monday.plusDays(6))) {
            sum += d.getHours();
        }
        return sum;
    }

    /** Hours of the opening time (Monday to Saturday) that have no doctor, nurse or receptionist on duty. */
    public List<String> findGaps(LocalDate anyDayOfWeek) {
        LocalDate monday = weekStart(anyDayOfWeek);
        List<Duty> duties = dutyRepo.findBetween(monday, monday.plusDays(6));
        List<String> gaps = new ArrayList<>();
        if (duties.isEmpty()) {
            gaps.add("There is no roster for this week yet. Press 'Generate roster for this week'.");
            return gaps;
        }
        // whole hours only, counted as numbers (LocalTime would wrap around at midnight and loop for ever)
        int firstHour = open.getMinute() == 0 ? open.getHour() : open.getHour() + 1;
        int closeSeconds = close.toSecondOfDay();
        for (int i = 0; i < 6; i++) {
            LocalDate date = monday.plusDays(i);
            for (String role : COVERED_ROLES) {
                Integer gapStart = null;
                int hour = firstHour;
                for (; (hour + 1) * 3600 <= closeSeconds; hour++) {
                    boolean covered = false;
                    for (Duty d : duties) {
                        if (d.getStaff().getRole().equals(role) && d.covers(date, LocalTime.of(hour, 0))) {
                            covered = true;
                            break;
                        }
                    }
                    if (!covered && gapStart == null) {
                        gapStart = hour;
                    }
                    if (covered && gapStart != null) {
                        gaps.add(date.format(DAY) + ": no " + role.toLowerCase() + " " + LocalTime.of(gapStart, 0) + "-" + LocalTime.of(hour, 0));
                        gapStart = null;
                    }
                }
                if (gapStart != null) {
                    gaps.add(date.format(DAY) + ": no " + role.toLowerCase() + " " + LocalTime.of(gapStart, 0) + "-" + LocalTime.of(Math.min(hour, 23), hour > 23 ? 59 : 0));
                }
            }
        }
        return gaps;
    }

    private boolean hasOverlap(User staff, LocalDate date, LocalTime start, LocalTime end) {
        for (Duty d : dutyRepo.findByStaffBetween(staff.getUserId(), date, date)) {
            if (d.overlaps(date, start, end)) {
                return true;
            }
        }
        return false;
    }

    private Room findStationRoom(RoomType type) {
        if (type == null) {
            return null;
        }
        return roomRepo.findAll().stream().filter(r -> r.isActive() && r.getType() == type).findFirst().orElse(null);
    }
}
