package nabz.ui;

import nabz.app.AppContext;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Decides which screens each role can see. */
final class ScreenFactory {
    private static final Map<String, Function<AppContext, List<UseCasePane>>> SCREENS = Map.of(
            "RECEPTIONIST", app -> List.of(
                    new BookAppointmentPane(app.bookingController),
                    new CheckInPane(app.checkInController),
                    new EmergencyOverridePane(app.overrideController),
                    new BillingPane(app.billingController),
                    new MyDutiesPane(app.dutyController)),
            "NURSE", app -> List.of(
                    new AssessPane(app.triageController),
                    new ReassessPane(app.reassessmentController),
                    new MyDutiesPane(app.dutyController)),
            "DOCTOR", app -> List.of(
                    new CallNextPane(app.queueController, app.session.getUser().getUserId()),
                    new RecordConsultationPane(app.consultationController),
                    new WritePrescriptionPane(app.prescriptionController),
                    new MyDutiesPane(app.dutyController)),
            "ADMIN", app -> List.of(
                    new DashboardPane(app.dashboardController),
                    new ManageUsersPane(app.userManagementController),
                    new TriageRulesPane(app.triageRuleController),
                    new AnalyticsPane(app.analyticsController),
                    new RoomsPane(app.roomController),
                    new DutyRosterPane(app.dutyController),
                    new MedicineStockPane(app.pharmacyController),
                    new FeesPane(app.feeController),
                    new AuditLogPane(app.auditController),
                    new MyDutiesPane(app.dutyController)),
            "PHARMACIST", app -> List.of(
                    new DispensePane(app.pharmacyController),
                    new MedicineStockPane(app.pharmacyController),
                    new MyDutiesPane(app.dutyController)),
            "SUPPORT", app -> List.of(
                    new MyDutiesPane(app.dutyController)));

    private ScreenFactory() {
    }

    static List<UseCasePane> forRole(String role, AppContext app) {
        return SCREENS.get(role).apply(app);
    }
}
