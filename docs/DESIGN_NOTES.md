# Nabz e Faryaad - Clinic Management Extension: Design Notes

Nabz e Faryaad began as a triage and appointment system. It now runs the whole clinic:
**triage and appointments + room allocation + staff duty roster + pharmacy + billing + audit + dashboard.**
Everything that existed before (booking, check-in, triage, emergency override, reassessment, queue, consultation, prescription,
analytics, triage rules, user management) works as before.

## 1. Who uses what

| Role | Screens |
|---|---|
| Receptionist | Book Appointment, Check In Patient, Emergency Override, **Billing and Payments**, My Duties |
| Triage nurse | Assess, Reassess, My Duties |
| Doctor | Call Next, Record Consultation, Write Prescription, My Duties |
| Pharmacist (support staff) | **Dispense Medicines, Medicine Stock**, My Duties |
| Other support staff | My Duties |
| Admin | **Clinic Dashboard**, Manage Users, Triage Rules, Analytics, **Rooms and Doctor Allocation, Duty Roster, Medicine Stock, Consultation Fees, Audit Log**, My Duties |

Bold = new. The header shows the doctor's room of the day ("Room 101 today"). Booking and check-in show the doctor's room.

## 2. Architecture

The existing layers are kept. Every new module follows the same path: **Pane (JavaFX) -> Controller -> Service -> Repository -> DataSource -> Oracle**, with the rules inside the **domain** classes.

```mermaid
flowchart LR
  UI[JavaFX Panes] --> C[Controllers<br/>check role, call one use case]
  C --> S[Services<br/>RoomAllocator, RosterService,<br/>PharmacyService, BillingService,<br/>AuditService, DashboardService]
  S --> D[Domain<br/>Room, Duty, Medicine, Invoice...]
  S --> R[Repositories]
  R --> DS[(DataSource / Oracle)]
```

### Patterns and principles (where to find them)

| Principle / pattern | Example in the code |
|---|---|
| Information Expert | `Medicine` protects its own stock (never below 0). `Invoice` works out subtotal, discount, total, paid, balance and status. `Room.findClash` knows if it is free. `Doctor.getRoomOn(date)` knows the doctor's room. |
| Creator | `Invoice` creates its lines and payments. `Dispensing` creates its items. |
| Polymorphism (no `instanceof`) | `User.planDuty(date, rotation)` is overridden by Doctor, Nurse, Receptionist, Admin, SupportStaff, so `RosterService` never asks "what role is this?". Same for `User.canDispense()`, `canManageStock()`, `getScreenKey()`, `getLocationToday()`. |
| Pure Fabrication | `RoomAllocator`, `RosterService`, `PharmacyService`, `BillingService`, `AuditService`, `DashboardService` hold work that belongs to no single domain class. |
| Controller (GRASP) | One controller per area; each checks the role with `Session.currentAs(...)` or a capability method, then calls one service. |
| Template Method | All new repositories extend `BaseRepository` and only say how to read and write their table. |
| Low coupling | `PharmacyService` gets `Consumer<Runnable> transaction`, not the database class. `DutyPlan` is a small record, so the generator depends on no role. |
| Factory | `UserFactory` creates the new role `SUPPORT`. |
| Fail safe | `AuditService` never stops the real action if the log cannot be written. Failed saves undo the change in memory. |

## 3. Business rules (all enforced in code, all covered by checks)

| Area | Rule |
|---|---|
| Rooms | Only active **consultation** rooms go to doctors. A doctor gets a room only on a working day. Two doctors never share a room at overlapping times on one day. A room used by doctors cannot be switched off or changed to another type. Room hours follow the doctor's shift automatically. |
| Roster | Past days are never changed. No overlapping duties for one person. Max 48 hours a week. Manual duties are inside clinic hours and only for non-doctors (doctors follow their schedule). Coverage check: every hour needs a doctor, nurse and receptionist (Mon-Sat). |
| Pharmacy | A prescription is given completely or not at all. Stock never below zero. Every change has a history line. A medicine name must match exactly one medicine. Only the pharmacist dispenses. Only the admin changes prices. |
| Billing | Only a completed visit is billed, once. Fee = fee of the doctor's specialty. Medicines are billed from what was really given, at the price of that day. Discount 0-20%. A payment is never more than the balance. A bill with payments cannot be cancelled (no refunds). Status is calculated, never stored. |
| Audit | Logins (also failed), user changes, rooms, duties, medicines, stock, bills, payments and fees are logged. The program cannot edit or delete log lines. |

## 4. Data model (new tables)

```mermaid
erDiagram
  ROOM ||--o{ ROOM_ASSIGNMENT : "used on a day by"
  APP_USER ||--o{ ROOM_ASSIGNMENT : "doctor"
  APP_USER ||--o{ DUTY : "staff"
  ROOM |o--o{ DUTY : "station"
  MEDICINE ||--o{ STOCK_MOVEMENT : history
  PRESCRIPTION ||--o| DISPENSING : "given as"
  DISPENSING ||--|{ DISPENSING_ITEM : contains
  MEDICINE ||--o{ DISPENSING_ITEM : "which"
  SPECIALTY ||--o| SPECIALTY_FEE : "fee"
  APPOINTMENT ||--o| INVOICE : "billed by"
  INVOICE ||--|{ INVOICE_LINE : contains
  INVOICE ||--o{ PAYMENT : "paid by"
  APP_USER ||--o{ AUDIT_LOG : "did"
```

`schema_clinic.sql` creates each missing table at start-up, so an **old database keeps all its data**. The role check of `APP_USER` is widened to allow `SUPPORT` (automatic, and if the database refuses, only adding support staff is affected).

## 5. Main flow: visit -> pharmacy -> bill

```mermaid
sequenceDiagram
  participant D as Doctor
  participant P as Pharmacist
  participant R as Receptionist
  participant S as System
  D->>S: record consultation, write prescription
  P->>S: Dispense (PharmacyService.dispense)
  S->>S: check every line, stock down, history lines, save (one transaction)
  R->>S: Create bill (BillingService.createInvoice)
  S->>S: consultation fee + dispensed medicines, discount
  R->>S: Record payment(s)
  S->>S: balance 0 -> status Paid
```

## 6. Which existing files were touched (nothing was removed)

`User`, `Doctor`, `ClinicAdmin`, `Receptionist`, `TriageNurse`: new methods only. `UserFactory`, `UserRepository`: new role SUPPORT. `BaseRepository`: `evict`. `DatabaseInitializer`: creates the new tables, widens the role check. `LoginController`, `UserManagementController`: audit calls. `AppContext`: wiring and demo data. Screens: `MainWindow`, `LoginPane`, `ClinicApp`, `ScreenFactory`, `CheckInPane`, `BookAppointmentPane`, `ManageUsersPane` (job title box), `app.css` (new look), `schema.sql` (role list). All other classes are unchanged.

## 7. Testing

* `run-checks.sh` / `run-checks.bat` runs **75 logic checks** (rooms, roster, pharmacy, billing, audit, dashboard) with a fake database. Needs only a JDK.
* Manual test script (about 10 minutes):
  1. `admin / admin123`: Dashboard -> Rooms and Doctor Allocation -> Auto-allocate -> Duty Roster -> Generate -> Consultation Fees.
  2. `reception / recep123`: book an appointment (room shown), check in.
  3. `nurse / nurse123`: assess the patient. `drsara / doctor123`: call next, record consultation, write prescription with "Paracetamol" and "Cetirizine".
  4. `pharmacy / pharma123`: Dispense Medicines -> give. Medicine Stock -> check the history.
  5. `reception`: Billing -> create bill with 10% discount -> pay in two parts -> Show bill.
  6. `admin`: Dashboard (money collected, stock), Audit Log (all the actions above).

## 8. Known limits (honest list, good future work)

* No refunds and no insurance/panel billing.
* The audit log is protected by the program, not by the database (a DBA could still change rows).
* Medicine names in prescriptions are free text; the pharmacy matches them to the list. A drop-down in the prescription screen would be better.
* One clinic branch, one currency (whole rupees).
* Passwords are hashed by the existing code; no password-reset flow.
