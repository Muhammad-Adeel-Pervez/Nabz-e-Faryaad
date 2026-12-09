package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;

import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

/** Factory: the rest of the program does not need to know the User subclasses. */
public class UserFactory {
    private interface Creator {
        User create(int id, String name, String username, String password);
    }

    private final Map<String, Creator> creators = new HashMap<>();

    public UserFactory() {
        creators.put("ADMIN", (id, n, u, p) -> new ClinicAdmin(id, n, u, p, ""));
        creators.put("NURSE", (id, n, u, p) -> new TriageNurse(id, n, u, p, "", "Morning"));
        creators.put("RECEPTIONIST", (id, n, u, p) -> new Receptionist(id, n, u, p, "", 1));
        creators.put("SUPPORT", (id, n, u, p) -> new SupportStaff(id, n, u, p, "", "Support Staff"));
        creators.put("DOCTOR", (id, n, u, p) -> new Doctor(id, n, u, p, "", null, "MON,TUE,WED,THU,FRI",
                LocalTime.of(9, 0), LocalTime.of(17, 0), 20));
    }

    public User createUser(String role, String name, String username, String password,
                           Specialty specialty, String workingHours) {
        Creator creator = role == null ? null : creators.get(role.toUpperCase());
        if (creator == null) {
            throw new ValidationException("Please choose a role.");
        }
        User user = creator.create(IdGenerator.next("user"), name, username, password);
        user.updateProfile(specialty, workingHours); // only a doctor does something here
        return user;
    }

    public java.util.Set<String> getRoles() {
        return new java.util.TreeSet<>(creators.keySet());
    }
}
