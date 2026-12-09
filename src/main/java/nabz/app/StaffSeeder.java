package nabz.app;

import nabz.domain.*;
import nabz.repository.UserRepository;
import nabz.service.UserFactory;

/** Adds the extra demo staff (a second nurse and receptionist, support staff) if they are missing. Old accounts are not changed. */
final class StaffSeeder {
    private StaffSeeder() {
    }

    static void seedIfMissing(UserRepository userRepo, Clinic clinic, UserFactory factory) {
        add(userRepo, clinic, factory, "RECEPTIONIST", "Kamran Ali", "reception2", "recep123", u -> ((Receptionist) u).setDeskNo(2));
        add(userRepo, clinic, factory, "NURSE", "Nadia Iqbal", "nurse2", "nurse123", u -> ((TriageNurse) u).setShift("Evening"));
        add(userRepo, clinic, factory, "SUPPORT", "Imran Shah", "pharmacy", "pharma123", u -> ((SupportStaff) u).setJobTitle("Pharmacist"));
        add(userRepo, clinic, factory, "SUPPORT", "Rashid Mehmood", "labtech", "lab12345", u -> ((SupportStaff) u).setJobTitle("Lab Technician"));
    }

    private static void add(UserRepository userRepo, Clinic clinic, UserFactory factory, String role, String name,
                            String username, String password, java.util.function.Consumer<User> setup) {
        if (userRepo.existsByUsername(username)) {
            return;
        }
        try {
            User user = factory.createUser(role, name, username, password, null, null);
            setup.accept(user);
            userRepo.save(user);
            clinic.addEmployee(user);
        } catch (RuntimeException e) {
            System.err.println("Could not add demo staff " + username + ": " + e.getMessage());
        }
    }
}
