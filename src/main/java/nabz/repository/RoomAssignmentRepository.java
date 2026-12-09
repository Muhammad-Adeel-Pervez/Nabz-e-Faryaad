package nabz.repository;

import nabz.domain.Doctor;
import nabz.domain.Room;
import nabz.domain.RoomAssignment;
import nabz.domain.User;

import java.util.ArrayList;
import java.util.List;

/** Saves "doctor sits in room on day" (table ROOM_ASSIGNMENT) and keeps the Doctor and Room objects in step. */
public class RoomAssignmentRepository extends BaseRepository<RoomAssignment> {
    private final RoomRepository roomRepo;
    private final UserRepository userRepo;

    public RoomAssignmentRepository(DataSource ds, RoomRepository roomRepo, UserRepository userRepo) {
        super(ds);
        this.roomRepo = roomRepo;
        this.userRepo = userRepo;
    }

    @Override protected int idOf(RoomAssignment a) { return a.getAssignmentId(); }

    @Override
    protected void persist(RoomAssignment a) {
        upsert("UPDATE ROOM_ASSIGNMENT SET room_id = ?, doctor_id = ?, day_code = ? WHERE assignment_id = ?",
                new Object[]{a.getRoom().getRoomId(), a.getDoctor().getUserId(), a.getDayCode(), a.getAssignmentId()},
                "INSERT INTO ROOM_ASSIGNMENT (assignment_id, room_id, doctor_id, day_code) VALUES (?, ?, ?, ?)",
                new Object[]{a.getAssignmentId(), a.getRoom().getRoomId(), a.getDoctor().getUserId(), a.getDayCode()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM ROOM_ASSIGNMENT WHERE assignment_id = ?", id); }

    @Override
    public void save(RoomAssignment a) {
        super.save(a);
        link(a);
    }

    @Override
    public void delete(int id) {
        RoomAssignment a = records.get(id);
        super.delete(id);
        if (a != null) {
            a.getDoctor().removeRoomAssignment(a);
            a.getRoom().removeAssignment(a);
        }
    }

    @Override
    public void load() {
        records.clear();
        for (RoomAssignment a : dataSource.query("SELECT * FROM ROOM_ASSIGNMENT ORDER BY assignment_id", rs -> {
            Room room = roomRepo.findById(rs.getInt("room_id"));
            User doctor = userRepo.findById(rs.getInt("doctor_id"));
            if (room == null || !(doctor instanceof Doctor)) {
                return null; // a broken row is skipped instead of stopping the program
            }
            return new RoomAssignment(rs.getInt("assignment_id"), room, (Doctor) doctor, rs.getString("day_code"));
        })) {
            if (a != null) {
                records.put(a.getAssignmentId(), a);
                link(a);
            }
        }
        seedIds("roomassignment");
    }

    public List<RoomAssignment> findByDoctor(int doctorId) {
        List<RoomAssignment> list = new ArrayList<>();
        for (RoomAssignment a : records.values()) {
            if (a.getDoctor().getUserId() == doctorId) {
                list.add(a);
            }
        }
        return list;
    }

    private void link(RoomAssignment a) {
        a.getDoctor().addRoomAssignment(a);
        a.getRoom().addAssignment(a);
    }
}
