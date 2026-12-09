package nabz.repository;

import nabz.domain.Doctor;
import nabz.domain.User;

import java.util.ArrayList;
import java.util.List;

/** Doctors are users with the role DOCTOR, so this repository works on top of UserRepository. */
public class DoctorRepository extends BaseRepository<Doctor> {
    private final UserRepository userRepo;

    public DoctorRepository(DataSource ds, UserRepository userRepo) {
        super(ds);
        this.userRepo = userRepo;
    }

    @Override protected int idOf(Doctor d) { return d.getUserId(); }
    @Override protected void persist(Doctor d) { userRepo.save(d); }
    @Override protected void remove(int id) { userRepo.delete(id); }
    @Override public void load() { /* doctors are loaded by UserRepository */ }

    @Override
    public Doctor findById(int id) {
        User u = userRepo.findById(id);
        return (u != null && "DOCTOR".equals(u.getRole())) ? (Doctor) u : null;
    }

    @Override
    public List<Doctor> findAll() {
        List<Doctor> list = new ArrayList<>();
        for (User u : userRepo.findAll()) {
            if ("DOCTOR".equals(u.getRole()) && u.isActive()) {
                list.add((Doctor) u);
            }
        }
        return list;
    }

    public List<Doctor> findBySpecialty(String specialty) {
        List<Doctor> list = new ArrayList<>();
        for (Doctor d : findAll()) {
            if (d.getSpecialty() != null && d.getSpecialty().getName().equalsIgnoreCase(specialty)) {
                list.add(d);
            }
        }
        return list;
    }
}
