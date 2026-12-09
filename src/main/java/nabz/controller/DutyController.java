package nabz.controller;

import nabz.domain.ClinicAdmin;
import nabz.domain.Duty;
import nabz.domain.Room;
import nabz.domain.User;
import nabz.exception.ValidationException;
import nabz.repository.DutyRepository;
import nabz.repository.RoomRepository;
import nabz.repository.UserRepository;
import nabz.service.AuditService;
import nabz.service.RosterService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Clinic management: the duty roster. The admin plans it; every staff member can see their own duties. */
public class DutyController {
    private final UserRepository userRepo;
    private final RoomRepository roomRepo;
    private final DutyRepository dutyRepo;
    private final RosterService roster;
    private final Session session;
    private final AuditService audit;

    public DutyController(UserRepository userRepo, RoomRepository roomRepo, DutyRepository dutyRepo,
                          RosterService roster, Session session, AuditService audit) {
        this.audit = audit;
        this.userRepo = userRepo;
        this.roomRepo = roomRepo;
        this.dutyRepo = dutyRepo;
        this.roster = roster;
        this.session = session;
    }

    // ---------- admin ----------

    public List<User> getStaff() {
        session.currentAs(ClinicAdmin.class);
        List<User> list = new ArrayList<>();
        for (User u : userRepo.findAll()) {
            if (u.isActive()) {
                list.add(u);
            }
        }
        return list;
    }

    public List<Room> getActiveRooms() {
        session.currentAs(ClinicAdmin.class);
        List<Room> list = new ArrayList<>();
        for (Room r : roomRepo.findAll()) {
            if (r.isActive()) {
                list.add(r);
            }
        }
        return list;
    }

    public List<Duty> getWeek(LocalDate anyDay) {
        session.currentAs(ClinicAdmin.class);
        LocalDate monday = RosterService.weekStart(requireDate(anyDay));
        return dutyRepo.findBetween(monday, monday.plusDays(6));
    }

    public RosterService.Result generateWeek(LocalDate anyDay) {
        session.currentAs(ClinicAdmin.class);
        RosterService.Result result = roster.generateWeek(requireDate(anyDay), getStaff());
        audit.record(session.getUser(), "ROSTER_GENERATED", "week of " + RosterService.weekStart(anyDay) + ": " + result.created() + " duties");
        return result;
    }

    public Duty addDuty(User staff, LocalDate date, String start, String end, String name, Room room) {
        session.currentAs(ClinicAdmin.class);
        Duty duty = roster.addManual(staff, date, parseTime(start, "Start time"), parseTime(end, "End time"), name, room);
        audit.record(session.getUser(), "DUTY_ADDED", staff.getName() + " " + date + " " + duty.getStart() + "-" + duty.getEnd() + " " + duty.getName());
        return duty;
    }

    public void removeDuty(Duty duty) {
        session.currentAs(ClinicAdmin.class);
        roster.remove(duty);
        audit.record(session.getUser(), "DUTY_REMOVED", duty.getStaff().getName() + " " + duty.getDate() + " " + duty.getName());
    }

    public List<String> getGaps(LocalDate anyDay) {
        session.currentAs(ClinicAdmin.class);
        return roster.findGaps(requireDate(anyDay));
    }

    public double getWeeklyHours(User staff, LocalDate anyDay) {
        session.currentAs(ClinicAdmin.class);
        return roster.weeklyHours(staff.getUserId(), requireDate(anyDay));
    }

    // ---------- every logged in user ----------

    public List<Duty> getMyDuties(LocalDate anyDay) {
        User me = session.getUser();
        if (me == null) {
            throw new ValidationException("Please log in first.");
        }
        LocalDate monday = RosterService.weekStart(requireDate(anyDay));
        return dutyRepo.findByStaffBetween(me.getUserId(), monday, monday.plusDays(6));
    }

    private static LocalDate requireDate(LocalDate date) {
        if (date == null) {
            throw new ValidationException("Please choose a date.");
        }
        return date;
    }

    private static LocalTime parseTime(String text, String field) {
        try {
            return LocalTime.parse(text == null ? "" : text.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException(field + " must look like 09:00 (24 hour clock).");
        }
    }
}
