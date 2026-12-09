package nabz.controller;

import nabz.domain.ClinicAdmin;
import nabz.domain.Doctor;
import nabz.domain.IdGenerator;
import nabz.domain.Room;
import nabz.domain.RoomType;
import nabz.exception.ValidationException;
import nabz.repository.DoctorRepository;
import nabz.repository.RoomRepository;
import nabz.service.AuditService;
import nabz.service.RoomAllocator;

import java.util.List;

/** Clinic management: rooms and the allocation of rooms to doctors. Only the admin can use it. */
public class RoomController {
    private final RoomRepository roomRepo;
    private final DoctorRepository doctorRepo;
    private final RoomAllocator allocator;
    private final Session session;
    private final AuditService audit;

    public RoomController(RoomRepository roomRepo, DoctorRepository doctorRepo, RoomAllocator allocator, Session session,
                          AuditService audit) {
        this.audit = audit;
        this.roomRepo = roomRepo;
        this.doctorRepo = doctorRepo;
        this.allocator = allocator;
        this.session = session;
    }

    public List<Room> openRoomManagement() {
        session.currentAs(ClinicAdmin.class);
        return roomRepo.findAll();
    }

    public List<Doctor> getDoctors() {
        session.currentAs(ClinicAdmin.class);
        return doctorRepo.findAll();
    }

    public Room addRoom(String roomNo, String name, RoomType type, int floor) {
        session.currentAs(ClinicAdmin.class);
        Room room = new Room(IdGenerator.next("room"), roomNo, name, type, floor);
        if (roomRepo.findByRoomNo(room.getRoomNo()) != null) {
            throw new ValidationException("Room number " + room.getRoomNo() + " already exists.");
        }
        roomRepo.save(room);
        audit.record(session.getUser(), "ROOM_ADDED", room.getRoomNo() + " " + room.getName());
        return room;
    }

    public void editRoom(Room room, String roomNo, String name, RoomType type, int floor) {
        session.currentAs(ClinicAdmin.class);
        if (room == null) {
            throw new ValidationException("Please select a room from the list.");
        }
        Room other = roomRepo.findByRoomNo(roomNo);
        if (other != null && other != room) {
            throw new ValidationException("Room number " + roomNo.trim().toUpperCase() + " already exists.");
        }
        if (type != RoomType.CONSULTATION && !room.getAssignments().isEmpty()) {
            throw new ValidationException("This room is given to doctors. Remove those allocations before changing its type.");
        }
        Room backup = new Room(room.getRoomId(), room.getRoomNo(), room.getName(), room.getType(), room.getFloor());
        room.update(roomNo, name, type, floor);
        try {
            roomRepo.save(room);
        } catch (RuntimeException e) {
            room.update(backup.getRoomNo(), backup.getName(), backup.getType(), backup.getFloor());
            throw e;
        }
        audit.record(session.getUser(), "ROOM_EDITED", room.getRoomNo() + " " + room.getName());
    }

    /** Switches the room on or off. A room that doctors still use cannot be switched off. */
    public void toggleRoom(Room room) {
        session.currentAs(ClinicAdmin.class);
        if (room == null) {
            throw new ValidationException("Please select a room from the list.");
        }
        if (room.isActive()) {
            if (!room.getAssignments().isEmpty()) {
                throw new ValidationException("Doctors still use room " + room.getRoomNo()
                        + ". Move them to another room first.");
            }
            room.deactivate();
        } else {
            room.activate();
        }
        roomRepo.save(room);
        audit.record(session.getUser(), "ROOM_SWITCHED", room.getRoomNo() + (room.isActive() ? " on" : " off"));
    }

    public void assignRoom(Room room, Doctor doctor, String dayCode) {
        session.currentAs(ClinicAdmin.class);
        allocator.assign(room, doctor, dayCode);
        audit.record(session.getUser(), "ROOM_ASSIGNED", doctor.getName() + " -> room " + room.getRoomNo() + " on " + dayCode);
    }

    /** Returns the days that could not be given (empty list = everything done). */
    public List<String> assignRoomAllDays(Room room, Doctor doctor) {
        session.currentAs(ClinicAdmin.class);
        if (room == null || doctor == null) {
            throw new ValidationException("Please select a doctor and a room.");
        }
        List<String> problems = allocator.assignAllDays(room, doctor);
        audit.record(session.getUser(), "ROOM_ASSIGNED", doctor.getName() + " -> room " + room.getRoomNo() + " (all working days)");
        return problems;
    }

    public void removeRoom(Doctor doctor, String dayCode) {
        session.currentAs(ClinicAdmin.class);
        allocator.unassign(doctor, dayCode);
        audit.record(session.getUser(), "ROOM_REMOVED", doctor.getName() + " room removed on " + dayCode);
    }

    public RoomAllocator.Result autoAllocate() {
        session.currentAs(ClinicAdmin.class);
        RoomAllocator.Result result = allocator.autoAllocate(doctorRepo.findAll());
        audit.record(session.getUser(), "ROOMS_AUTO", result.assigned() + " room(s) given");
        return result;
    }

    /** Everything the admin should look at: clashes and working days without a room. */
    public List<String> checkAllocation() {
        session.currentAs(ClinicAdmin.class);
        List<String> problems = allocator.findProblems();
        problems.addAll(allocator.findMissingRooms(doctorRepo.findAll()));
        return problems;
    }
}
