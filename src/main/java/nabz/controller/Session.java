package nabz.controller;

import nabz.domain.User;
import nabz.exception.ValidationException;

/** Remembers who is logged in. Controllers ask it for the current user. */
public class Session {
    private User user;

    public void login(User user) { this.user = user; }

    public void logout() { this.user = null; }

    public User getUser() { return user; }

    /** Gives the logged in user as the role the action needs. Another role is not allowed. */
    public <T extends User> T currentAs(Class<T> role) {
        if (user == null || !role.isInstance(user)) {
            throw new ValidationException("You are not allowed to do this action.");
        }
        return role.cast(user);
    }
}
