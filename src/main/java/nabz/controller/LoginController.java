package nabz.controller;

import nabz.domain.User;
import nabz.exception.ValidationException;
import nabz.repository.UserRepository;
import nabz.service.AuditService;

public class LoginController {
    private final UserRepository userRepo;
    private final Session session;
    private final AuditService audit;

    public LoginController(UserRepository userRepo, Session session, AuditService audit) {
        this.userRepo = userRepo;
        this.session = session;
        this.audit = audit;
    }

    public User login(String username, String password) {
        User user = userRepo.findByUsername(username);
        if (user == null || !user.verifyPassword(password)) {
            audit.recordAnonymous(username, "LOGIN_FAILED", "Wrong username or password");
            throw new ValidationException("Wrong username or password.");
        }
        if (!user.isActive()) {
            throw new ValidationException("This account is not active. Please contact the admin.");
        }
        session.login(user);
        audit.record(user, "LOGIN", user.getRole());
        return user;
    }

    public void logout() {
        audit.record(session.getUser(), "LOGOUT", "");
        session.logout();
    }
}
