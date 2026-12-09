package nabz.domain;

import java.util.HashMap;
import java.util.Map;

/** Gives the next free id for each kind of object (patient, appointment, ...). */
public final class IdGenerator {
    private static final Map<String, Integer> LAST = new HashMap<>();

    private IdGenerator() {
    }

    public static synchronized int next(String type) {
        int value = LAST.getOrDefault(type, 0) + 1;
        LAST.put(type, value);
        return value;
    }

    /** Called when data is loaded, so new ids start after the biggest saved id. */
    public static synchronized void seed(String type, int biggestId) {
        LAST.merge(type, biggestId, Math::max);
    }

    public static synchronized void reset() {
        LAST.clear();
    }
}
