package nabz.repository;

import nabz.domain.Duty;
import nabz.domain.Room;
import nabz.domain.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Saves the duty roster (table DUTY). */
public class DutyRepository extends BaseRepository<Duty> {
    private final UserRepository userRepo;
    private final RoomRepository roomRepo;

    public DutyRepository(DataSource ds, UserRepository userRepo, RoomRepository roomRepo) {
        super(ds);
        this.userRepo = userRepo;
        this.roomRepo = roomRepo;
    }

    @Override protected int idOf(Duty d) { return d.getDutyId(); }

    @Override
    protected void persist(Duty d) {
        Object roomId = d.getRoom() == null ? null : d.getRoom().getRoomId();
        upsert("UPDATE DUTY SET staff_id = ?, duty_date = ?, start_time = ?, end_time = ?, duty_name = ?, room_id = ?, is_auto = ? WHERE duty_id = ?",
                new Object[]{d.getStaff().getUserId(), d.getDate(), d.getStart(), d.getEnd(), d.getName(), roomId, d.isAuto(), d.getDutyId()},
                "INSERT INTO DUTY (duty_id, staff_id, duty_date, start_time, end_time, duty_name, room_id, is_auto) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{d.getDutyId(), d.getStaff().getUserId(), d.getDate(), d.getStart(), d.getEnd(), d.getName(), roomId, d.isAuto()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM DUTY WHERE duty_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (Duty d : dataSource.query("SELECT * FROM DUTY ORDER BY duty_id", rs -> {
            User staff = userRepo.findById(rs.getInt("staff_id"));
            if (staff == null) {
                return null; // a broken row is skipped
            }
            Integer roomId = DataSource.readInt(rs, "room_id");
            Room room = roomId == null ? null : roomRepo.findById(roomId);
            return new Duty(rs.getInt("duty_id"), staff, DataSource.readDate(rs, "duty_date"), DataSource.readTime(rs, "start_time"),
                    DataSource.readTime(rs, "end_time"), rs.getString("duty_name"), room, DataSource.readBool(rs, "is_auto"));
        })) {
            if (d != null) {
                records.put(d.getDutyId(), d);
            }
        }
        seedIds("duty");
    }

    /** Duties from one date to another date (both included), by date, time and name. */
    public List<Duty> findBetween(LocalDate from, LocalDate to) {
        List<Duty> list = new ArrayList<>();
        for (Duty d : records.values()) {
            if (!d.getDate().isBefore(from) && !d.getDate().isAfter(to)) {
                list.add(d);
            }
        }
        list.sort(Comparator.comparing(Duty::getDate).thenComparing(Duty::getStart).thenComparing(d -> d.getStaff().getName()));
        return list;
    }

    public List<Duty> findByStaffBetween(int staffId, LocalDate from, LocalDate to) {
        List<Duty> list = new ArrayList<>();
        for (Duty d : findBetween(from, to)) {
            if (d.getStaff().getUserId() == staffId) {
                list.add(d);
            }
        }
        return list;
    }
}
