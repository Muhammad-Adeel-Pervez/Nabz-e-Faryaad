package nabz.app;

import nabz.controller.*;
import nabz.domain.Clinic;
import nabz.repository.*;
import nabz.service.*;

/**
 * Creates and connects all the parts of the program (the layers):
 * database layer (repositories) -> business layer (services, controllers) -> UI uses the controllers.
 */
public class AppContext {
    public final DataSource dataSource;
    public final Session session = new Session();

    // database layer
    public final SpecialtyRepository specialtyRepo;
    public final ClinicRepository clinicRepo;
    public final UserRepository userRepo;
    public final DoctorRepository doctorRepo;
    public final PatientRepository patientRepo;
    public final AppointmentRepository appointmentRepo;
    public final SymptomRepository symptomRepo;
    public final TriageRuleRepository ruleRepo;
    public final QueueRepository queueRepo;
    public final ConsultationRepository consultationRepo;
    public final PrescriptionRepository prescriptionRepo;
    public final ReportRepository reportRepo;
    public final RoomRepository roomRepo;
    public final RoomAssignmentRepository roomAssignmentRepo;
    public final DutyRepository dutyRepo;
    public final MedicineRepository medicineRepo;
    public final StockMovementRepository stockMovementRepo;
    public final SpecialtyFeeRepository specialtyFeeRepo;
    public final DispensingRepository dispensingRepo;
    public final InvoiceRepository invoiceRepo;
    public final AuditRepository auditRepo;

    // business layer: services
    public final QueueManager queueManager;
    public final AppointmentScheduler scheduler;
    public final PriorityCalculator calculator;
    public final UserFactory userFactory = new UserFactory();
    public final ReportExporterFactory exporterFactory = new ReportExporterFactory();
    public final RoomAllocator roomAllocator;
    public final RosterService rosterService;
    public final PharmacyService pharmacyService;
    public final BillingService billingService;
    public final AuditService auditService;
    public final DashboardService dashboardService;

    // business layer: controllers
    public final LoginController loginController;
    public final BookingController bookingController;
    public final CheckInController checkInController;
    public final EmergencyOverrideController overrideController;
    public final TriageController triageController;
    public final ReassessmentController reassessmentController;
    public final SchedulingController schedulingController;
    public final QueueController queueController;
    public final ConsultationController consultationController;
    public final PrescriptionController prescriptionController;
    public final UserManagementController userManagementController;
    public final TriageRuleController triageRuleController;
    public final AnalyticsController analyticsController;
    public final RoomController roomController;
    public final DutyController dutyController;
    public final PharmacyController pharmacyController;
    public final BillingController billingController;
    public final FeeController feeController;
    public final AuditController auditController;
    public final DashboardController dashboardController;

    public final Clinic clinic;

    /** Connects to the database from db.properties. */
    public static AppContext start() {
        DataSource ds = DataSource.fromConfig();
        ds.connect();
        return new AppContext(ds);
    }

    public AppContext(DataSource ds) {
        this.dataSource = ds;
        DatabaseInitializer.ensureSchema(ds);
        DatabaseInitializer.ensureSupportRole(ds);
        DatabaseInitializer.ensureClinicExtensions(ds);

        specialtyRepo = new SpecialtyRepository(ds);
        clinicRepo = new ClinicRepository(ds);
        userRepo = new UserRepository(ds, specialtyRepo);
        doctorRepo = new DoctorRepository(ds, userRepo);
        patientRepo = new PatientRepository(ds);
        appointmentRepo = new AppointmentRepository(ds, patientRepo, userRepo);
        symptomRepo = new SymptomRepository(ds);
        ruleRepo = new TriageRuleRepository(ds);
        queueRepo = new QueueRepository(ds, appointmentRepo, userRepo, symptomRepo);
        consultationRepo = new ConsultationRepository(ds, appointmentRepo);
        prescriptionRepo = new PrescriptionRepository(ds, consultationRepo);
        reportRepo = new ReportRepository(ds, userRepo);
        roomRepo = new RoomRepository(ds);
        roomAssignmentRepo = new RoomAssignmentRepository(ds, roomRepo, userRepo);
        dutyRepo = new DutyRepository(ds, userRepo, roomRepo);
        medicineRepo = new MedicineRepository(ds);
        stockMovementRepo = new StockMovementRepository(ds, medicineRepo, userRepo);
        specialtyFeeRepo = new SpecialtyFeeRepository(ds, specialtyRepo);
        dispensingRepo = new DispensingRepository(ds, prescriptionRepo, medicineRepo, userRepo);
        invoiceRepo = new InvoiceRepository(ds, appointmentRepo, userRepo);
        auditRepo = new AuditRepository(ds, userRepo);

        // load in the order the tables depend on each other
        specialtyRepo.load();
        clinicRepo.load();
        userRepo.load();
        patientRepo.load();
        appointmentRepo.load();
        symptomRepo.load();
        ruleRepo.load();
        queueRepo.load();
        consultationRepo.load();
        prescriptionRepo.load();
        reportRepo.load();
        roomRepo.load();
        roomAssignmentRepo.load();
        dutyRepo.load();
        medicineRepo.load();
        stockMovementRepo.load();
        specialtyFeeRepo.load();
        dispensingRepo.load();
        invoiceRepo.load();
        auditRepo.load();

        Clinic loaded = clinicRepo.getClinic();
        if (loaded == null) {
            loaded = DataSeeder.seed(clinicRepo, specialtyRepo, userRepo, patientRepo, symptomRepo, ruleRepo, userFactory,
                    appointmentRepo, queueRepo, consultationRepo);
        } else {
            userRepo.setClinic(loaded);
            userRepo.findAll().forEach(loaded::addEmployee);
        }
        clinic = loaded;

        queueManager = new QueueManager(queueRepo);
        scheduler = new AppointmentScheduler(doctorRepo);
        calculator = new RuleBasedPriorityCalculator(ruleRepo);
        roomAllocator = new RoomAllocator(roomRepo, roomAssignmentRepo);
        RoomSeeder.seedIfEmpty(roomRepo, roomAllocator, doctorRepo);
        StaffSeeder.seedIfMissing(userRepo, clinic, userFactory);
        rosterService = new RosterService(dutyRepo, roomRepo, clinic.getOpenTime(), clinic.getCloseTime());
        RoomSeeder.seedRoster(dutyRepo, rosterService, userRepo);
        pharmacyService = new PharmacyService(medicineRepo, stockMovementRepo, dispensingRepo, prescriptionRepo, ds::transaction);
        billingService = new BillingService(invoiceRepo, specialtyFeeRepo, dispensingRepo, appointmentRepo);
        auditService = new AuditService(auditRepo);
        dashboardService = new DashboardService(appointmentRepo, queueRepo, invoiceRepo, medicineRepo, dutyRepo, roomRepo, doctorRepo,
                rosterService, pharmacyService);
        PharmacySeeder.seedFees(specialtyRepo, specialtyFeeRepo);
        PharmacySeeder.seedMedicines(medicineRepo, pharmacyService, userRepo);

        loginController = new LoginController(userRepo, session, auditService);
        bookingController = new BookingController(patientRepo, doctorRepo, appointmentRepo, scheduler, specialtyRepo, session);
        checkInController = new CheckInController(appointmentRepo, queueRepo, queueManager, session);
        overrideController = new EmergencyOverrideController(queueManager, queueRepo, session);
        triageController = new TriageController(queueManager, queueRepo, symptomRepo, calculator, session);
        reassessmentController = new ReassessmentController(queueManager, queueRepo, symptomRepo, calculator, ruleRepo, session);
        schedulingController = new SchedulingController(scheduler, doctorRepo, appointmentRepo);
        queueController = new QueueController(queueManager, queueRepo, appointmentRepo, session);
        consultationController = new ConsultationController(appointmentRepo, consultationRepo, queueRepo, session);
        prescriptionController = new PrescriptionController(consultationRepo, prescriptionRepo, session);
        userManagementController = new UserManagementController(userRepo, specialtyRepo, userFactory, clinic, session, auditService);
        triageRuleController = new TriageRuleController(symptomRepo, ruleRepo, calculator, session);
        analyticsController = new AnalyticsController(queueRepo, reportRepo, exporterFactory, doctorRepo, session);
        roomController = new RoomController(roomRepo, doctorRepo, roomAllocator, session, auditService);
        dutyController = new DutyController(userRepo, roomRepo, dutyRepo, rosterService, session, auditService);
        pharmacyController = new PharmacyController(medicineRepo, stockMovementRepo, pharmacyService, session, auditService);
        billingController = new BillingController(billingService, session, auditService);
        feeController = new FeeController(specialtyRepo, specialtyFeeRepo, session, auditService);
        auditController = new AuditController(auditRepo, session);
        dashboardController = new DashboardController(dashboardService, session);

        queueManager.reorder();
    }
}
