package nabz.domain;

import java.time.LocalTime;

/**
 * What a staff member would normally do on one day. Each role makes its own plan (Polymorphism),
 * so the roster generator never asks "what kind of user is this?".
 * room = a fixed room (a doctor's room). stationType = the kind of room the duty needs, if any.
 */
public record DutyPlan(LocalTime start, LocalTime end, String name, Room room, RoomType stationType) {
}
