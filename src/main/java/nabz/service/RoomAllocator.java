package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.RoomAssignmentRepository;
import nabz.repository.RoomRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Gives consultation rooms to doctors (Pure Fabrication: this work belongs to no single domain class).
 * Rule: in one room, two doctors never work at the same time on the same day.
 */
public class RoomAllocator {
    /** What an automatic allocation did. */
    public record Result(int assigned, List<String> problems) {
    }

    private final RoomRepository roomRepo;
    private final RoomAssignmentRepository assignmentRepo;

    public RoomAllocator(RoomRepository roomRepo, RoomAssignmentRepository assignmentRepo) {
        this.roomRepo = roomRepo;
        this.assignmentRepo = assignmentRepo;
    }

    /** Puts the doctor in the room on one day. A room that the doctor already has on that day is replaced. */
    public RoomAssignment assign(Room room, Doctor doctor, String dayCode) {
        if (room == null) {
            throw new ValidationException("Please select a room.");
        }
        if (doctor == null) {
            throw new ValidationException("Please select a doctor.");
        }
        if (dayCode == null || !RoomAssignment.DAY_CODES.contains(dayCode.trim().toUpperCase())) {
            throw new ValidationException("Please choose a day (MON to SUN).");
        }
        String day = dayCode.trim().toUpperCase();
        if (!room.isActive()) {
            throw new ValidationException("Room " + room.getRoomNo() + " is not active.");
        }
        if (room.getType() != RoomType.CONSULTATION) {
            throw new ValidationException("Room " + room.getRoomNo() + " is a " + room.getType() + " room. Doctors can only get consultation rooms.");
        }
        if (!doctor.isActive()) {
            throw new ValidationException(doctor.getName() + " is not active.");
        }
        if (!doctor.getWorkingDays().contains(day)) {
            throw new ValidationException(doctor.getName() + " does not work on " + day + ".");
        }
        RoomAssignment old = doctor.getRoomAssignment(day);
        if (old != null && old.getRoom() == room) {
            return old; // nothing to change
        }
        RoomAssignment clash = room.findClash(doctor, day, old);
        if (clash != null) {
            throw new ValidationException("Room " + room.getRoomNo() + " is already used on " + day + " by "
                    + clash.getDoctor().getName() + " (" + clash.getStart() + "-" + clash.getEnd() + ").");
        }
        RoomAssignment created = new RoomAssignment(IdGenerator.next("roomassignment"), room, doctor, day);
        if (old != null) {
            assignmentRepo.delete(old.getAssignmentId());
        }
        try {
            assignmentRepo.save(created);
        } catch (RuntimeException e) {
            if (old != null) {
                assignmentRepo.save(old); // put the old room back, so nothing is lost
            }
            throw e;
        }
        return created;
    }

    /** Puts the doctor in the room on every working day. Returns the days that could not be given. */
    public List<String> assignAllDays(Room room, Doctor doctor) {
        List<String> problems = new ArrayList<>();
        for (String day : workingDaysOf(doctor)) {
            try {
                assign(room, doctor, day);
            } catch (ValidationException e) {
                problems.add(day + ": " + e.getMessage());
            }
        }
        return problems;
    }

    public void unassign(Doctor doctor, String dayCode) {
        RoomAssignment a = doctor == null ? null : doctor.getRoomAssignment(dayCode);
        if (a == null) {
            throw new ValidationException("This doctor has no room on " + dayCode + ".");
        }
        assignmentRepo.delete(a.getAssignmentId());
    }

    /**
     * Gives a room to every working day that has none. A doctor keeps the same room on all days when possible;
     * otherwise the room with the fewest doctors is chosen. Existing assignments are never changed.
     */
    public Result autoAllocate(List<Doctor> doctors) {
        int assigned = 0;
        List<String> problems = new ArrayList<>();
        for (Doctor doctor : doctors) {
            if (!doctor.isActive()) {
                continue;
            }
            for (String day : workingDaysOf(doctor)) {
                if (doctor.getRoomAssignment(day) != null) {
                    continue;
                }
                Room room = pickRoom(doctor, day);
                if (room == null) {
                    problems.add(doctor.getName() + " has no free consultation room on " + day + ".");
                    continue;
                }
                assign(room, doctor, day);
                assigned++;
            }
        }
        return new Result(assigned, problems);
    }

    private Room pickRoom(Doctor doctor, String day) {
        List<Room> candidates = new ArrayList<>();
        for (Room r : roomRepo.findAll()) {
            if (r.isActive() && r.getType() == RoomType.CONSULTATION && r.isFreeFor(doctor, day, null)) {
                candidates.add(r);
            }
        }
        candidates.sort(Comparator
                .comparing((Room r) -> !usesRoom(doctor, r))          // the doctor's usual room first
                .thenComparingInt(r -> r.getAssignments().size())     // then the least used room
                .thenComparing(Room::getRoomNo));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private boolean usesRoom(Doctor doctor, Room room) {
        return doctor.getRoomAssignments().stream().anyMatch(a -> a.getRoom() == room);
    }

    /** Problems that need the admin's attention: clashes, rooms on days a doctor no longer works, missing rooms. */
    public List<String> findProblems() {
        List<String> problems = new ArrayList<>();
        List<RoomAssignment> all = assignmentRepo.findAll();
        for (int i = 0; i < all.size(); i++) {
            RoomAssignment a = all.get(i);
            if (!a.getDoctor().getWorkingDays().contains(a.getDayCode())) {
                problems.add(a.getDoctor().getName() + " has room " + a.getRoom().getRoomNo() + " on " + a.getDayCode()
                        + " but no longer works that day.");
            }
            if (!a.getRoom().isActive()) {
                problems.add(a + " but the room is not active.");
            }
            for (int j = i + 1; j < all.size(); j++) {
                RoomAssignment b = all.get(j);
                boolean sameSlot = a.getRoom() == b.getRoom() && a.getDayCode().equals(b.getDayCode());
                if (sameSlot && a.getStart().isBefore(b.getEnd()) && b.getStart().isBefore(a.getEnd())) {
                    problems.add("Room " + a.getRoom().getRoomNo() + " is used by " + a.getDoctor().getName() + " and "
                            + b.getDoctor().getName() + " at the same time on " + a.getDayCode() + ".");
                }
            }
        }
        return problems;
    }

    /** Active doctors' working days that have no room, for the warning on the admin screen. */
    public List<String> findMissingRooms(List<Doctor> doctors) {
        List<String> missing = new ArrayList<>();
        for (Doctor d : doctors) {
            for (String day : workingDaysOf(d)) {
                if (d.getRoomAssignment(day) == null) {
                    missing.add(d.getName() + " has no room on " + day + ".");
                }
            }
        }
        return missing;
    }

    private List<String> workingDaysOf(Doctor doctor) {
        List<String> days = new ArrayList<>();
        for (String day : RoomAssignment.DAY_CODES) {
            if (doctor.getWorkingDays().contains(day)) {
                days.add(day);
            }
        }
        return days;
    }
}
