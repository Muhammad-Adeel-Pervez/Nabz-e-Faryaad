package nabz.domain;

import nabz.exception.ValidationException;

import java.util.ArrayList;
import java.util.List;

/** A physical room of the clinic. It knows which doctors use it on which days (Information Expert). */
public class Room {
    private final int roomId;
    private String roomNo;
    private String name;
    private RoomType type;
    private int floor;
    private boolean active = true;
    private final List<RoomAssignment> assignments = new ArrayList<>();

    public Room(int roomId, String roomNo, String name, RoomType type, int floor) {
        this.roomId = roomId;
        update(roomNo, name, type, floor);
    }

    /** All checks of the room details are here, so a wrong room can never exist. */
    public final void update(String roomNo, String name, RoomType type, int floor) {
        if (roomNo == null || !roomNo.trim().matches("[A-Za-z0-9\\-]{1,10}")) {
            throw new ValidationException("Room number must be 1 to 10 letters, digits or '-' (for example 101).");
        }
        if (name == null || name.isBlank() || name.trim().length() > 60) {
            throw new ValidationException("Room name is required (up to 60 characters).");
        }
        if (type == null) {
            throw new ValidationException("Please choose the room type.");
        }
        if (floor < 0 || floor > 20) {
            throw new ValidationException("Floor must be between 0 and 20.");
        }
        this.roomNo = roomNo.trim().toUpperCase();
        this.name = name.trim();
        this.type = type;
        this.floor = floor;
    }

    public void activate() { this.active = true; }

    public void deactivate() { this.active = false; }

    public void addAssignment(RoomAssignment a) {
        if (!assignments.contains(a)) {
            assignments.add(a);
        }
    }

    public void removeAssignment(RoomAssignment a) {
        assignments.remove(a);
    }

    /** True if no other doctor uses this room at the same time on that day. The ignored assignment is not counted. */
    public boolean isFreeFor(Doctor doctor, String dayCode, RoomAssignment ignore) {
        return findClash(doctor, dayCode, ignore) == null;
    }

    /** The assignment of another doctor that overlaps with the doctor's shift on that day, or null. */
    public RoomAssignment findClash(Doctor doctor, String dayCode, RoomAssignment ignore) {
        for (RoomAssignment other : assignments) {
            if (other == ignore || other.getDoctor() == doctor || !other.getDayCode().equals(dayCode)) {
                continue;
            }
            boolean overlap = doctor.getShiftStart().isBefore(other.getEnd()) && other.getStart().isBefore(doctor.getShiftEnd());
            if (overlap) {
                return other;
            }
        }
        return null;
    }

    public int getRoomId() { return roomId; }
    public String getRoomNo() { return roomNo; }
    public String getName() { return name; }
    public RoomType getType() { return type; }
    public int getFloor() { return floor; }
    public boolean isActive() { return active; }
    public List<RoomAssignment> getAssignments() { return new ArrayList<>(assignments); }

    @Override
    public String toString() { return roomNo + " - " + name; }
}
