package nabz.domain;

/** What a room is used for. Only CONSULTATION rooms can be given to doctors. */
public enum RoomType {
    CONSULTATION("Consultation"),
    TRIAGE("Triage"),
    PROCEDURE("Procedure");

    private final String label;

    RoomType(String label) {
        this.label = label;
    }

    @Override
    public String toString() { return label; }
}
