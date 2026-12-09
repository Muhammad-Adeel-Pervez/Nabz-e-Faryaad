package nabz.repository;

import nabz.domain.*;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Saves all staff roles in one table (APP_USER). The role decides which extra columns are used. */
public class UserRepository extends BaseRepository<User> {
    private interface Builder { User build(ResultSet rs) throws SQLException; }

    private static final String DUMMY = "temp123"; // replaced by the saved hash right after

    private final SpecialtyRepository specialtyRepo;
    private final Map<String, Builder> builders = new HashMap<>();
    private Clinic clinic;

    /** extra columns: shift_name, desk_no, working_days, shift_start, shift_end, avg_consult_minutes, specialty_id */
    private static final Map<String, Function<User, Object[]>> EXTRA = Map.of(
            "ADMIN", u -> new Object[7],
            "NURSE", u -> new Object[]{((TriageNurse) u).getShift(), null, null, null, null, null, null},
            "RECEPTIONIST", u -> new Object[]{null, ((Receptionist) u).getDeskNo(), null, null, null, null, null},
            "SUPPORT", u -> new Object[]{((SupportStaff) u).getJobTitle(), null, null, null, null, null, null},
            "DOCTOR", u -> {
                Doctor d = (Doctor) u;
                return new Object[]{null, null, d.getWorkingDays(), d.getShiftStart(), d.getShiftEnd(),
                        d.getAvgConsultMinutes(), d.getSpecialty() == null ? null : d.getSpecialty().getSpecialtyId()};
            });

    public UserRepository(DataSource ds, SpecialtyRepository specialtyRepo) {
        super(ds);
        this.specialtyRepo = specialtyRepo;
        builders.put("ADMIN", rs -> new ClinicAdmin(rs.getInt("user_id"), rs.getString("full_name"),
                rs.getString("username"), DUMMY, rs.getString("contact_no")));
        builders.put("NURSE", rs -> new TriageNurse(rs.getInt("user_id"), rs.getString("full_name"),
                rs.getString("username"), DUMMY, rs.getString("contact_no"), rs.getString("shift_name")));
        builders.put("SUPPORT", rs -> new SupportStaff(rs.getInt("user_id"), rs.getString("full_name"),
                rs.getString("username"), DUMMY, rs.getString("contact_no"), rs.getString("shift_name")));
        builders.put("RECEPTIONIST", rs -> new Receptionist(rs.getInt("user_id"), rs.getString("full_name"),
                rs.getString("username"), DUMMY, rs.getString("contact_no"), rs.getInt("desk_no")));
        builders.put("DOCTOR", rs -> {
            Integer sid = DataSource.readInt(rs, "specialty_id");
            return new Doctor(rs.getInt("user_id"), rs.getString("full_name"), rs.getString("username"), DUMMY,
                    rs.getString("contact_no"), sid == null ? null : specialtyRepo.findById(sid),
                    rs.getString("working_days"), DataSource.readTime(rs, "shift_start"),
                    DataSource.readTime(rs, "shift_end"), rs.getInt("avg_consult_minutes"));
        });
    }

    public void setClinic(Clinic clinic) { this.clinic = clinic; }

    @Override protected int idOf(User u) { return u.getUserId(); }

    @Override
    protected void persist(User u) {
        Object[] x = EXTRA.get(u.getRole()).apply(u);
        Object clinicId = clinic == null ? null : clinic.getClinicId();
        upsert("UPDATE APP_USER SET user_role = ?, full_name = ?, username = ?, pwd_hash = ?, contact_no = ?, is_active = ?, "
                        + "shift_name = ?, desk_no = ?, working_days = ?, shift_start = ?, shift_end = ?, avg_consult_minutes = ?, "
                        + "specialty_id = ?, clinic_id = ? WHERE user_id = ?",
                new Object[]{u.getRole(), u.getName(), u.getUsername(), u.getPasswordHash(), u.getContactNo(), u.isActive(),
                        x[0], x[1], x[2], x[3], x[4], x[5], x[6], clinicId, u.getUserId()},
                "INSERT INTO APP_USER (user_id, user_role, full_name, username, pwd_hash, contact_no, is_active, shift_name, "
                        + "desk_no, working_days, shift_start, shift_end, avg_consult_minutes, specialty_id, clinic_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{u.getUserId(), u.getRole(), u.getName(), u.getUsername(), u.getPasswordHash(), u.getContactNo(),
                        u.isActive(), x[0], x[1], x[2], x[3], x[4], x[5], x[6], clinicId});
    }

    @Override protected void remove(int id) { dataSource.update("DELETE FROM APP_USER WHERE user_id = ?", id); }

    @Override
    public void load() {
        records.clear();
        for (User u : dataSource.query("SELECT * FROM APP_USER ORDER BY user_id", rs -> {
            User user = builders.get(rs.getString("user_role")).build(rs);
            user.restorePasswordHash(rs.getString("pwd_hash"));
            if (!DataSource.readBool(rs, "is_active")) {
                user.deactivate();
            }
            return user;
        })) {
            records.put(u.getUserId(), u);
        }
        seedIds("user");
    }

    public boolean existsByUsername(String username) {
        return findByUsername(username) != null;
    }

    public User findByUsername(String username) {
        if (username == null) return null;
        return records.values().stream().filter(u -> u.getUsername().equalsIgnoreCase(username.trim()))
                .findFirst().orElse(null);
    }
}
