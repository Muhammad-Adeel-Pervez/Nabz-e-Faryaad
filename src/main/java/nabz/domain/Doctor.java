package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Information Expert: a Doctor knows its shift, its consultation time and its appointments. */
public class Doctor extends User {
    private static final List<String> DAYS = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private Specialty specialty;
    private String workingDays;
    private LocalTime shiftStart;
    private LocalTime shiftEnd;
    private int avgConsultMinutes;
    private final List<Appointment> appointments = new ArrayList<>();
    private final List<RoomAssignment> roomAssignments = new ArrayList<>();

    public Doctor(int userId, String name, String username, String password, String contactNo,
                  Specialty specialty, String workingDays, LocalTime shiftStart, LocalTime shiftEnd,
                  int avgConsultMinutes) {
        super(userId, name, username, password, contactNo);
        this.specialty = specialty;
        setSchedule(workingDays, shiftStart, shiftEnd, avgConsultMinutes);
    }

    private void setSchedule(String days, LocalTime start, LocalTime end, int avgMinutes) {
        if (days == null || days.isBlank()) {
            throw new ValidationException("Working days are required.");
        }
        String cleaned = days.toUpperCase().replace(" ", "");
        for (String d : cleaned.split(",")) {
            if (!DAYS.contains(d)) {
                throw new ValidationException("Wrong day name: " + d + ". Use MON,TUE,WED,THU,FRI,SAT,SUN.");
            }
        }
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ValidationException("Shift end must be after shift start.");
        }
        if (avgMinutes < 5 || avgMinutes > 120) {
            throw new ValidationException("Average consultation time must be 5 to 120 minutes.");
        }
        this.workingDays = cleaned;
        this.shiftStart = start;
        this.shiftEnd = end;
        this.avgConsultMinutes = avgMinutes;
    }

    @Override
    public String getRole() { return "DOCTOR"; }

    /** workingHours looks like: MON,TUE,WED 09:00-17:00 */
    @Override
    public void updateProfile(Specialty newSpecialty, String workingHours) {
        if (workingHours != null && !workingHours.isBlank()) {
            String[] parts = workingHours.trim().split("\\s+");
            if (parts.length != 2 || !parts[1].contains("-")) {
                throw new ValidationException("Working hours must look like: MON,TUE,WED 09:00-17:00");
            }
            String[] range = parts[1].split("-");
            try {
                setSchedule(parts[0], LocalTime.parse(range[0]), LocalTime.parse(range[1]), avgConsultMinutes);
            } catch (java.time.format.DateTimeParseException e) {
                throw new ValidationException("Times must look like 09:00 (24 hour clock).");
            }
        }
        if (newSpecialty != null) {
            this.specialty = newSpecialty;
        }
    }

    @Override
    public boolean hasUpcomingWork() {
        LocalDate today = LocalDate.now();
        return appointments.stream().anyMatch(a -> !a.getDate().isBefore(today) && a.isPending());
    }

    public void removeAppointment(Appointment a) {
        appointments.remove(a);
    }

    @Override
    public String getDetails() {
        return (specialty == null ? "" : specialty.getName() + ", ") + getWorkingHours();
    }

    @Override
    public String getWorkingHours() {
        return workingDays + " " + shiftStart + "-" + shiftEnd;
    }

    public boolean worksOn(LocalDate date) {
        return workingDays.contains(DAYS.get(date.getDayOfWeek().getValue() - 1));
    }

    /** Free slots of one day, one slot for each average consultation time. */
    public List<LocalTime> getFreeSlots(LocalDate date) {
        List<LocalTime> free = new ArrayList<>();
        if (!worksOn(date)) {
            return free;
        }
        LocalTime t = shiftStart;
        while (true) {
            LocalTime next = t.plusMinutes(avgConsultMinutes);
            if (next.isBefore(t) || next.isAfter(shiftEnd)) {
                break;
            }
            boolean past = date.equals(LocalDate.now()) && t.isBefore(LocalTime.now());
            if (!past && isSlotFree(date, t)) {
                free.add(t);
            }
            t = next;
        }
        return free;
    }

    public boolean isSlotFree(LocalDate date, LocalTime time) {
        return appointments.stream().noneMatch(a -> a.getStatus() != AppointmentStatus.CANCELLED
                && a.getDate().equals(date) && a.getScheduledTime().equals(time));
    }

    /** How many minutes late the doctor is: the first waiting patient has passed the expected time. */
    public int getDelayMinutes(LocalTime now) {
        LocalDate today = LocalDate.now();
        return appointments.stream()
                .filter(a -> a.getDate().equals(today) && a.getQueueEntry() != null
                        && a.getQueueEntry().getStatus() == QueueStatus.WAITING)
                .map(Appointment::getExpectedTime)
                .min(Comparator.naturalOrder())
                .map(expected -> now.isAfter(expected) ? (int) ChronoUnit.MINUTES.between(expected, now) : 0)
                .orElse(0);
    }

    /** Today's appointments that have not started yet, in time order. */
    public List<Appointment> getPendingAppointments(LocalTime from) {
        LocalDate today = LocalDate.now();
        List<Appointment> list = new ArrayList<>();
        for (Appointment a : appointments) {
            boolean waiting = a.getStatus() == AppointmentStatus.CHECKED_IN;
            if (a.getDate().equals(today) && a.isPending() && (waiting || !a.getExpectedTime().isBefore(from))) {
                list.add(a);
            }
        }
        list.sort(Comparator.comparing(Appointment::getExpectedTime));
        return list;
    }

    public boolean isBusy() {
        LocalDate today = LocalDate.now();
        return appointments.stream().anyMatch(a -> a.getDate().equals(today)
                && a.getStatus() == AppointmentStatus.IN_PROGRESS);
    }

    public int getLoad(LocalDate date) {
        return (int) appointments.stream().filter(a -> a.getDate().equals(date)
                && a.getStatus() != AppointmentStatus.CANCELLED).count();
    }

    // ---------- duty roster (clinic management) ----------

    /** A doctor's duty is the working schedule of the doctor, in the room that was allocated for that day. */
    @Override
    public Optional<DutyPlan> planDuty(LocalDate date, int rotation) {
        if (!worksOn(date)) {
            return Optional.empty();
        }
        return Optional.of(new DutyPlan(shiftStart, shiftEnd,
                "OPD" + (specialty == null ? "" : " - " + specialty.getName()), getRoomOn(date), RoomType.CONSULTATION));
    }

    @Override
    public boolean allowsManualDuty() { return false; }

    // ---------- room allocation (clinic management) ----------

    public void addRoomAssignment(RoomAssignment a) {
        if (!roomAssignments.contains(a)) {
            roomAssignments.add(a);
        }
    }

    public void removeRoomAssignment(RoomAssignment a) {
        roomAssignments.remove(a);
    }

    public List<RoomAssignment> getRoomAssignments() { return new ArrayList<>(roomAssignments); }

    /** The room of this doctor on a weekday code like MON, or null if there is none. */
    public RoomAssignment getRoomAssignment(String dayCode) {
        return roomAssignments.stream().filter(r -> r.getDayCode().equals(dayCode)).findFirst().orElse(null);
    }

    /** The room of this doctor on a date, or null. */
    public Room getRoomOn(LocalDate date) {
        RoomAssignment a = getRoomAssignment(DAYS.get(date.getDayOfWeek().getValue() - 1));
        return a == null ? null : a.getRoom();
    }

    /** Text for screens, for example "Room 101". Empty when the doctor has no room that day. */
    public String getRoomLabel(LocalDate date) {
        Room room = getRoomOn(date);
        return room == null ? "" : "Room " + room.getRoomNo();
    }

    @Override
    public String getLocationToday() {
        LocalDate today = LocalDate.now();
        if (!worksOn(today)) {
            return "";
        }
        String label = getRoomLabel(today);
        return label.isEmpty() ? "No room today" : label + " today";
    }

    public void addAppointment(Appointment a) {
        if (!appointments.contains(a)) {
            appointments.add(a);
        }
    }

    public List<Appointment> getAppointments() { return new ArrayList<>(appointments); }
    @Override
    public Specialty getSpecialty() { return specialty; }
    public String getWorkingDays() { return workingDays; }
    public LocalTime getShiftStart() { return shiftStart; }
    public LocalTime getShiftEnd() { return shiftEnd; }
    public int getAvgConsultMinutes() { return avgConsultMinutes; }
}
