package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalTime;
import java.util.List;

/**
 * "Doctor D sits in room R on day X". The hours are always the doctor's current shift,
 * so when the shift of a doctor is edited, the room hours follow it automatically.
 */
public class RoomAssignment {
    public static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final int assignmentId;
    private final Room room;
    private final Doctor doctor;
    private final String dayCode;

    public RoomAssignment(int assignmentId, Room room, Doctor doctor, String dayCode) {
        if (room == null) {
            throw new ValidationException("Please select a room.");
        }
        if (doctor == null) {
            throw new ValidationException("Please select a doctor.");
        }
        if (dayCode == null || !DAY_CODES.contains(dayCode.trim().toUpperCase())) {
            throw new ValidationException("Please choose a day (MON to SUN).");
        }
        this.assignmentId = assignmentId;
        this.room = room;
        this.doctor = doctor;
        this.dayCode = dayCode.trim().toUpperCase();
    }

    public LocalTime getStart() { return doctor.getShiftStart(); }
    public LocalTime getEnd() { return doctor.getShiftEnd(); }

    public int getAssignmentId() { return assignmentId; }
    public Room getRoom() { return room; }
    public Doctor getDoctor() { return doctor; }
    public String getDayCode() { return dayCode; }

    @Override
    public String toString() { return doctor.getName() + " in room " + room.getRoomNo() + " on " + dayCode; }
}
