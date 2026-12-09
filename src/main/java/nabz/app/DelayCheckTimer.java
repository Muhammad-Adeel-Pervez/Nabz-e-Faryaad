package nabz.app;

import nabz.controller.SchedulingController;
import nabz.domain.Doctor;

import java.time.LocalTime;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/**
 * The "System Timer" actor of UC-6. It wakes up every few seconds and asks the controller
 * to find late doctors and move their appointments. The work runs on the UI thread (uiExecutor),
 * so the screens and the timer never change the data at the same time.
 */
public class DelayCheckTimer {
    private final SchedulingController controller;
    private final Executor uiExecutor;
    private final IntConsumer onMoved;
    private ScheduledExecutorService scheduler;

    public DelayCheckTimer(SchedulingController controller, Executor uiExecutor, IntConsumer onMoved) {
        this.controller = controller;
        this.uiExecutor = uiExecutor;
        this.onMoved = onMoved;
    }

    public void start(int everySeconds) {
        stop();
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "delay-check-timer");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(() -> uiExecutor.execute(this::runOnce), everySeconds, everySeconds, TimeUnit.SECONDS);
    }

    public void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    /** One check. Returns how many appointments were moved. */
    public int runOnce() {
        LocalTime now = LocalTime.now();
        int moved = 0;
        try {
            for (Doctor doctor : controller.checkDelays(now)) {
                moved += controller.rescheduleAppointments(doctor.getUserId(), doctor.getDelayMinutes(now)).size();
            }
        } catch (RuntimeException e) {
            System.err.println("Delay check failed: " + e.getMessage());
        }
        if (moved > 0 && onMoved != null) {
            onMoved.accept(moved);
        }
        return moved;
    }
}
