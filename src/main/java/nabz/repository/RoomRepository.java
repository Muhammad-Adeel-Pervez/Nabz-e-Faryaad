package nabz.repository;

import nabz.domain.Room;
import nabz.domain.RoomType;

import java.util.List;

/** Saves the rooms of the clinic (table ROOM). */
public class RoomRepository extends BaseRepository<Room> {
    public RoomRepository(DataSource ds) { super(ds); }

    @Override protected int idOf(Room r) { return r.getRoomId(); }

    @Override
    protected void persist(Room r) {
        upsert("UPDATE ROOM SET room_no = ?, room_name = ?, room_type = ?, floor_no = ?, is_active = ? WHERE room_id = ?",
                new Object[]{r.getRoomNo(), r.getName(), r.getType(), r.getFloor(), r.isActive(), r.getRoomId()},
                "INSERT INTO ROOM (room_id, room_no, room_name, room_type, floor_no, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{r.getRoomId(), r.getRoomNo(), r.getName(), r.getType(), r.getFloor(), r.isActive()});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM ROOM WHERE room_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        List<Room> rooms = dataSource.query("SELECT * FROM ROOM ORDER BY room_id", rs -> {
            Room room = new Room(rs.getInt("room_id"), rs.getString("room_no"), rs.getString("room_name"),
                    RoomType.valueOf(rs.getString("room_type")), rs.getInt("floor_no"));
            if (!DataSource.readBool(rs, "is_active")) {
                room.deactivate();
            }
            return room;
        });
        for (Room r : rooms) {
            records.put(r.getRoomId(), r);
        }
        seedIds("room");
    }

    public Room findByRoomNo(String roomNo) {
        if (roomNo == null) return null;
        return records.values().stream().filter(r -> r.getRoomNo().equalsIgnoreCase(roomNo.trim())).findFirst().orElse(null);
    }
}
