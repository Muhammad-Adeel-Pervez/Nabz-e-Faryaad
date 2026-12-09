NABZ E FARYAAD - Smart Clinic Appointment and Triage System
Group: Muhammad Adeel Pervez (25i-0507), Muhammad Ahmed (25i-0962)   Section F
Language: Java (JavaFX screens, JDBC, Oracle database)

HOW TO RUN
1. Oracle XE must be running, with the user nabz / nabz123 (see db.properties in src/main/resources).
2. Open the folder in IntelliJ IDEA: Open > pom.xml > Open as Project. Wait for Maven to finish.
3. File > Project Structure > Project: SDK = JDK 25.
4. Right click src/main/java/nabz/app/Launcher.java > Run 'Launcher.main()'.
   The first run creates all 16 tables and fills demo data (clinic, staff, patients, 7 days of visit history).
   (To check only the database: run src/main/java/nabz/app/DatabaseCheck.java.)
   (To delete all tables and start fresh: run sql/reset.sql in SQL Plus, then start the app again.)

DEMO LOGINS
  reception / recep123     Receptionist
  nurse / nurse123         Triage Nurse
  drsara, drali, drhina, drumar / doctor123   Doctors
  admin / admin123         Clinic Admin

SUGGESTED DEMO ORDER
  1. reception: Book Appointment (search "Ali", Show free slots, book) and "Book as walk-in", then Check In Patient.
  2. nurse: Assess Patient Symptoms (add Chest pain 4 + Cough 2, body checks, Calculate priority, Save), then Reassess.
  3. reception: Emergency Override on a waiting patient (reason is required).
  4. drsara: Call Next Patient, Record Consultation, Write Prescription (Print / view).
  5. admin: Manage Users and Doctors, Configure Triage Rules (change points, preview, save), View Analytics Reports (export PDF/CSV).
  6. UC-6 runs by itself: every 30 seconds the System Timer checks for late doctors and moves appointments
     (a yellow notice appears at the bottom). To see it: check in a patient whose appointment time passed 10+ minutes ago.

THREE LAYERS (separate packages)
  UI layer        nabz.ui          JavaFX screens (they only call controllers)
  Business layer  nabz.controller  12 use case controllers (+ AssessmentController parent, LoginController, Session)
                  nabz.service     QueueManager, AppointmentScheduler, PriorityCalculator, UserFactory, ReportExporter ...
                  nabz.domain      Patient, Appointment, Doctor, QueueEntry ... (domain model of Deliverable 4)
  Database layer  nabz.repository  DataSource, Repository<T>, BaseRepository<T>, one repository for each entity (JDBC)
  Other           nabz.app (AppContext connects the layers, DataSeeder, DelayCheckTimer), nabz.payroll (Deliverable 4, Part 3)

USE CASE  ->  SCREEN  ->  CONTROLLER  ->  MAIN CLASSES
  UC-1  Book Appointment            BookAppointmentPane      BookingController          AppointmentScheduler, Doctor.getFreeSlots, Patient.bookAppointment
  UC-2  Check In Patient            CheckInPane              CheckInController          Appointment.checkIn, QueueManager
  UC-3  Perform Emergency Override  EmergencyOverridePane    EmergencyOverrideController QueueEntry.applyOverride, QueueManager.reorder
  UC-4  Assess Patient Symptoms     AssessPane               TriageController           SymptomAssessment, RuleBasedPriorityCalculator
  UC-5  Reassess Waiting Patient    ReassessPane             ReassessmentController     QueueEntry.beginReassessment
  UC-6  Reschedule Delayed Appts    (runs in background)     SchedulingController       DelayCheckTimer, Doctor.getDelayMinutes, Appointment.reschedule
  UC-7  Call Next Patient           CallNextPane             QueueController            QueueManager.nextFor, QueueEntry.markCalled
  UC-8  Record Consultation         RecordConsultationPane   ConsultationController     Appointment.recordConsultation, Patient.getHistory
  UC-9  Write Prescription          WritePrescriptionPane    PrescriptionController     Consultation.createPrescription, Prescription.generateDocument
  UC-10 Manage Users and Doctors    ManageUsersPane          UserManagementController   UserFactory, User.updateProfile
  UC-11 Configure Triage Rules      TriageRulesPane          TriageRuleController       Symptom.setPoints, TriageRule
  UC-12 View Analytics Reports      AnalyticsPane            AnalyticsController        AnalyticalReport.compute, ReportExporterFactory (PDF / CSV)

OOP PRINCIPLES
  Encapsulation  private fields with getters and setters in all domain classes; checks inside the setters.
  Abstraction    abstract User, abstract AssessmentController, abstract BaseRepository<T>, abstract AssessmentPane;
                 interfaces Repository<T>, PriorityCalculator, ReportExporter.
  Inheritance    User -> ClinicAdmin, TriageNurse, Receptionist, Doctor;
                 AssessmentController -> TriageController, ReassessmentController; BaseRepository -> every repository.
  Polymorphism   user.getRole(), getDetails(), updateProfile() are called on the parent type User;
                 PriorityCalculator and ReportExporter are used through their interfaces; no instanceof is used in the business logic.

GRASP / GoF PATTERNS
  Controller, Information Expert, Creator, Low Coupling, High Cohesion, Pure Fabrication (QueueManager, AppointmentScheduler, repositories),
  Polymorphism / Protected Variations, Strategy (PriorityCalculator, ReportExporter), Factory (UserFactory, ReportExporterFactory),
  Template Method (BaseRepository.save).

DATABASE
  16 tables (src/main/resources/schema.sql), primary and foreign keys, check constraints.
  Every write runs inside a transaction (rollback on error). All input is checked before it is saved.
  Passwords are saved as SHA-256 hashes.

CLINIC MANAGEMENT EXTENSION
  STEP 1 (done): Rooms and doctor room allocation
    Admin tab "Rooms and Doctor Allocation" (RoomsPane -> RoomController -> RoomAllocator -> RoomRepository / RoomAssignmentRepository)
    - Add / edit / switch off rooms (Consultation, Triage, Procedure).
    - Give each doctor a room for each working day (one day, all days, or Auto-allocate). A room can never be used by
      two doctors at the same time on the same day; only active consultation rooms can be given.
    - Allocation check shows clashes and working days without a room.
    - Room number is shown in the header of the doctor, in Check In Patient and in the booking confirmation.
    - New tables ROOM and ROOM_ASSIGNMENT (src/main/resources/schema_clinic.sql) are created automatically, also in an
      old database, and the old data is kept. Demo rooms 101-105, T1, P1 are created and allocated on first start.

  STEP 2 (done): Staff duty roster
    Admin tab "Duty Roster" (DutyRosterPane -> DutyController -> RosterService -> DutyRepository -> Duty / DutyPlan)
    Every user has a tab "My Duties" (MyDutiesPane) with their own week.
    - New role SUPPORT (class SupportStaff: pharmacist, lab technician...). Demo logins: pharmacy / pharma123, labtech / lab12345,
      reception2 / recep123, nurse2 / nurse123 (evening nurse).
    - "Generate roster for this week" makes the duties of all active staff. Each role plans its own duty (User.planDuty, polymorphism):
      doctor = working hours + allocated room, nurse = Morning/Evening shift in the triage room, receptionist/support = rotating
      morning/evening, admin = 09:00-17:00 Mon-Fri. Sunday is off for non-doctors.
    - Rules: past days are never changed; no overlapping duties; max 48 hours per week; manual duties must be inside clinic hours;
      doctors cannot get manual duties (they follow Manage Users and Doctors).
    - Coverage check: every hour 08:00-20:00 (Mon-Sat) needs a doctor, a nurse and a receptionist, gaps are listed.
    - New table DUTY (schema_clinic.sql). Old databases also get the role SUPPORT added to the APP_USER role check automatically.

  BRANDING (logo and look)
    Logo: seal with a pulse trace (the "nabz") whose peak is a vermilion dot (the "faryaad", the cry), wordmark "Nabz-e" in a soft serif
    and "فریاد" in Nastaliq calligraphy. Files: src/main/resources/images/logo.png and mark.png (used by the program),
    branding/ (SVG and large PNG versions for reports, slides and posters).
    Colours (app.css): ink #1F2A30, vermilion #B8322A, deep teal #1F5C5A, warm paper #F6F1E7. Headings use a serif (Georgia),
    open tab is marked with a vermilion line, cards and tables look like a printed register. Branding.java loads the images and shows
    plain text if an image is missing, so the program always starts.

  STEP 3 (done): Billing and pharmacy
    Reception tab "Billing and Payments" (BillingPane -> BillingController -> BillingService -> InvoiceRepository / Invoice)
    - Finished visits wait in a list. "Create bill" makes a bill: consultation fee of the doctor's specialty + the medicines the
      pharmacist really gave (price of that day is saved). Discount 0-20%. Payments can be made in parts (cash, card, mobile wallet).
      A payment can never be more than the balance. A bill with payments cannot be cancelled (no refunds). Bill status is always
      worked out from lines, discount and payments, never stored. "Show bill" shows the receipt.
    - If the doctor wrote medicines but the pharmacy has not given them, the bill is blocked, unless "Bill without medicines" is ticked.
    Pharmacist tabs "Dispense Medicines" and "Medicine Stock" (PharmacyController -> PharmacyService -> MedicineRepository,
      StockMovementRepository, DispensingRepository). Login: pharmacy / pharma123 (Imran Shah, job title Pharmacist).
    - Dispensing checks every prescription line against the stock (quantity = times per day x days). All lines are given together
      or nothing is given; stock never goes below zero; every change writes a history line (opening, restock, dispensed, write-off).
      A medicine name written by the doctor must match one medicine in the list (full name, or a start of the name that fits only one).
    - Restock, write-off (reason required), add medicine. Low stock is shown at the top.
    Admin tabs "Medicine Stock" (can also edit name/price and switch a medicine off) and "Consultation Fees" (fee per specialty).
    Admin can now create a Pharmacist: Manage Users, role SUPPORT, and write Pharmacist in the job title box.
    New tables: MEDICINE, STOCK_MOVEMENT, DISPENSING, DISPENSING_ITEM, SPECIALTY_FEE, INVOICE, INVOICE_LINE, PAYMENT (schema_clinic.sql).
    Demo data: 15 medicines (two with low stock) and fees (General Medicine Rs 1,500, Pediatrics 1,800, Cardiology 3,000,
    Dermatology 2,000, ENT 2,000) are created on first start. Money is kept in whole rupees.

  STEP 4 (done): Dashboard, audit log, tests, documentation
    Admin tabs "Clinic Dashboard" (first tab) and "Audit Log".
    - Dashboard (DashboardPane -> DashboardController -> DashboardService): visits today (done, walk-in), patients in queue, money collected
      and billed today, unpaid balance, consultation rooms in use, chart of money collected in the last 7 days, who is on duty now,
      low-stock medicines and a "Needs attention" list (prescriptions waiting, unpaid bills, low stock, roster gaps). Read only.
    - Audit log (AuditService, table AUDIT_LOG): logins (also failed), user changes, rooms, duties, medicines, stock, bills, payments, fees.
      Writing the log never stops the real action. The admin can search by date and text. The program cannot edit or delete lines.
    - Bug fixed in the roster coverage check: it could loop for ever when the clinic closes very late (23:59). It now counts whole hours as numbers.
    - Tests: run-checks.sh or run-checks.bat runs 75 logic checks without a database. See docs/DESIGN_NOTES.md for architecture, patterns,
      rules, data model, flows, the manual test script and the list of known limits.
