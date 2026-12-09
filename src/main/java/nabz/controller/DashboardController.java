package nabz.controller;

import nabz.domain.ClinicAdmin;
import nabz.service.DashboardService;

import java.time.LocalDateTime;

/** The admin sees the state of the whole clinic on one screen. */
public class DashboardController {
    private final DashboardService service;
    private final Session session;

    public DashboardController(DashboardService service, Session session) {
        this.service = service;
        this.session = session;
    }

    public DashboardService.Snapshot openDashboard() {
        session.currentAs(ClinicAdmin.class);
        return service.snapshot(LocalDateTime.now());
    }
}
