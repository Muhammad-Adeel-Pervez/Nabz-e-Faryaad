package nabz.check;

import nabz.domain.*;
import nabz.repository.*;
import nabz.service.*;

import java.time.*;
import java.util.*;

/**
 * Logic checks of the clinic management modules (rooms, duty roster, pharmacy, billing, audit, dashboard).
 * They run without a database: a fake DataSource accepts every save. Run:
 *   javac -d out -sourcepath src/main/java src/test/java/nabz/check/ClinicLogicCheck.java
 *   java -cp out nabz.check.ClinicLogicCheck
 * (the JavaFX screens are not needed, because only controllers, services, repositories and domain classes are used)
 */
public class ClinicLogicCheck {
    static int passed = 0;

    /** A DataSource that does not touch a database. fail = true makes saving a dispensing record fail, to test rollback. */
    static class Fake extends DataSource {
        boolean fail = false;
        Fake() { super("", "", ""); }
        @Override public synchronized int update(String s, Object... p) {
            if (fail && s.startsWith("UPDATE DISPENSING SET")) throw new RuntimeException("db down");
            return 1;
        }
        @Override public synchronized <X> List<X> query(String s, RowMapper<X> m, Object... p) { return new ArrayList<>(); }
        @Override public synchronized void transaction(Runnable w) { w.run(); }
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError("FAILED: " + message);
        passed++;
        System.out.println("PASS " + message);
    }

    static void expect(Runnable r, String message) {
        try {
            r.run();
        } catch (nabz.exception.ValidationException e) {
            passed++;
            System.out.println("PASS " + message + "  ->  " + e.getMessage());
            return;
        }
        throw new AssertionError("FAILED (no error): " + message);
    }

    static void expectFailure(Runnable r, String message) {
        try {
            r.run();
        } catch (RuntimeException e) {
            passed++;
            System.out.println("PASS " + message + "  ->  " + e.getMessage());
            return;
        }
        throw new AssertionError("FAILED (no error): " + message);
    }

    public static void main(String[] args) {
        System.out.println("--- Step 1: rooms ---");
        rooms();
        System.out.println("--- Step 2: duty roster ---");
        roster();
        System.out.println("--- Step 3: pharmacy and billing ---");
        pharmacyAndBilling();
        System.out.println("--- Step 4: audit log and dashboard ---");
        auditAndDashboard();
        System.out.println("\nALL " + passed + " CHECKS PASSED");
    }

    static void rooms() {
    DataSource ds=new Fake(); SpecialtyRepository sr=new SpecialtyRepository(ds); UserRepository ur=new UserRepository(ds,sr);
    DoctorRepository dr=new DoctorRepository(ds,ur); RoomRepository rr=new RoomRepository(ds); RoomAssignmentRepository ar=new RoomAssignmentRepository(ds,rr,ur);
    UserFactory f=new UserFactory(); Specialty gm=new Specialty(1,"GM");
    String d="MON,TUE,WED,THU,FRI,SAT ";
    String[][] docs={{"Sara","09:00-17:00"},{"Ali","10:00-18:00"},{"Hina","09:00-15:00"},{"Umar","11:00-19:00"}};
    for(String[] x:docs) ur.save(f.createUser("DOCTOR","Dr "+x[0],"dr"+x[0],"doctor123",gm,d+x[1]));
    RoomAllocator al=new RoomAllocator(rr,ar);
    for(int i=1;i<=3;i++) rr.save(new Room(IdGenerator.next("room"),"10"+i,"C"+i,RoomType.CONSULTATION,1));
    rr.save(new Room(IdGenerator.next("room"),"T1","Triage",RoomType.TRIAGE,0));
    var r=al.autoAllocate(dr.findAll());
    System.out.println(r);
    check(r.assigned()==18 && r.problems().size()==6,"3 rooms, 4 overlapping doctors: 18 assigned, 6 unresolved");
    check(al.findProblems().isEmpty(),"no clashes after auto allocate");
    rr.save(new Room(IdGenerator.next("room"),"104","C4",RoomType.CONSULTATION,1));
    r=al.autoAllocate(dr.findAll()); check(r.assigned()==6&&r.problems().isEmpty(),"4th room resolves rest");
    check(al.findMissingRooms(dr.findAll()).isEmpty(),"no missing");
    Doctor sara=(Doctor)ur.findByUsername("drSara"); Doctor ali=(Doctor)ur.findByUsername("drAli");
    Room saraRoom=sara.getRoomAssignment("MON").getRoom();
    try{ al.assign(saraRoom,ali,"MON"); check(false,"clash must throw"); }catch(nabz.exception.ValidationException e){ check(true,"clash rejected: "+e.getMessage()); }
    try{ al.assign(rr.findByRoomNo("T1"),ali,"MON"); check(false,"triage must throw"); }catch(nabz.exception.ValidationException e){ check(true,"triage room rejected"); }
    try{ al.assign(saraRoom,sara,"SUN"); check(false,"off day must throw"); }catch(nabz.exception.ValidationException e){ check(true,"off day rejected"); }
    al.unassign(sara,"MON"); check(sara.getRoomAssignment("MON")==null && saraRoom.isFreeFor(sara,"MON",null),"unassign frees room");
    check(sara.getRoomLabel(java.time.LocalDate.of(2026,11,30)).isEmpty(),"label empty when none (Mon)");
    check(sara.getRoomLabel(java.time.LocalDate.of(2026,12,1)).startsWith("Room"),"label on Tue");
    check(!al.assignAllDays(rr.findByRoomNo("T1"),sara).isEmpty(),"assignAll reports problems");
    check(al.assignAllDays(saraRoom,sara).stream().noneMatch(x->x.startsWith("MON")),"assignAll restores MON");
    try{ new Room(9,"bad room","x",RoomType.CONSULTATION,1); check(false,"validation"); }catch(nabz.exception.ValidationException e){ check(true,"room validation"); }
  }

    static void roster() {
    DataSource ds=new Fake(); SpecialtyRepository sr=new SpecialtyRepository(ds); UserRepository ur=new UserRepository(ds,sr);
    DoctorRepository dr=new DoctorRepository(ds,ur); RoomRepository rr=new RoomRepository(ds); RoomAssignmentRepository ar=new RoomAssignmentRepository(ds,rr,ur);
    DutyRepository du=new DutyRepository(ds,ur,rr); UserFactory f=new UserFactory(); Specialty gm=new Specialty(1,"GM");
    String d="MON,TUE,WED,THU,FRI,SAT ";
    ur.save(f.createUser("ADMIN","Admin","admin","admin123",null,null));
    ur.save(f.createUser("DOCTOR","Dr A","dra","doctor123",gm,d+"09:00-17:00"));
    ur.save(f.createUser("DOCTOR","Dr B","drb","doctor123",gm,d+"11:00-20:00"));
    ur.save(f.createUser("DOCTOR","Dr C","drc","doctor123",gm,d+"08:00-14:00"));
    ur.save(f.createUser("RECEPTIONIST","R1","r1","recep123",null,null)); ur.save(f.createUser("RECEPTIONIST","R2","r2","recep123",null,null));
    User n1=f.createUser("NURSE","N1","n1","nurse123",null,null); ur.save(n1);
    User n2=f.createUser("NURSE","N2","n2","nurse123",null,null); ((TriageNurse)n2).setShift("Evening"); ur.save(n2);
    ur.save(f.createUser("SUPPORT","S1","s1","supp1234",null,null));
    for(int i=1;i<=3;i++) rr.save(new Room(IdGenerator.next("room"),"10"+i,"C"+i,RoomType.CONSULTATION,1));
    rr.save(new Room(IdGenerator.next("room"),"T1","Triage",RoomType.TRIAGE,0));
    new RoomAllocator(rr,ar).autoAllocate(dr.findAll());
    RosterService rs=new RosterService(du,rr,LocalTime.of(8,0),LocalTime.of(20,0));
    LocalDate nextMon=RosterService.weekStart(LocalDate.now().plusWeeks(1));
    var res=rs.generateWeek(nextMon,ur.findAll());
    System.out.println(res.created()+" created, notes="+res.notes());
    // admin 5 + doctors 18 + recep 12 + nurses 12 + support 6 = 53
    check(res.created()==53,"53 duties generated");
    check(rs.findGaps(nextMon).isEmpty(),"full coverage: "+rs.findGaps(nextMon));
    var res2=rs.generateWeek(nextMon,ur.findAll()); check(res2.removed()==53&&res2.created()==53,"regenerate replaces auto duties");
    User r1=ur.findByUsername("r1"); User dra=ur.findByUsername("dra");
    try{ rs.addManual(dra,nextMon,LocalTime.of(9,0),LocalTime.of(10,0),"x",null); check(false,"doctor manual"); }catch(nabz.exception.ValidationException e){ check(true,"doctor manual rejected"); }
    try{ rs.addManual(r1,nextMon,LocalTime.of(9,0),LocalTime.of(10,0),"Training",null); check(false,"overlap"); }catch(nabz.exception.ValidationException e){ check(true,"overlap rejected: "+e.getMessage()); }
    try{ rs.addManual(r1,LocalDate.now().minusDays(1),LocalTime.of(9,0),LocalTime.of(10,0),"Training",null); check(false,"past"); }catch(nabz.exception.ValidationException e){ check(true,"past rejected"); }
    // remove one nurse duty -> gap
    User nurse1=ur.findByUsername("n1"); Duty nd=du.findByStaffBetween(nurse1.getUserId(),nextMon,nextMon).get(0); rs.remove(nd);
    check(!rs.findGaps(nextMon).isEmpty(),"removing the only morning nurse shows a coverage gap: "+rs.findGaps(nextMon));
  }

    static void pharmacyAndBilling() {
    Fake ds=new Fake(); SpecialtyRepository sr=new SpecialtyRepository(ds); UserRepository ur=new UserRepository(ds,sr);
    PatientRepository pr=new PatientRepository(ds); AppointmentRepository ar=new AppointmentRepository(ds,pr,ur);
    ConsultationRepository cr=new ConsultationRepository(ds,ar); PrescriptionRepository rxr=new PrescriptionRepository(ds,cr);
    MedicineRepository mr=new MedicineRepository(ds); StockMovementRepository smr=new StockMovementRepository(ds,mr,ur);
    DispensingRepository dr=new DispensingRepository(ds,rxr,mr,ur); SpecialtyFeeRepository fr=new SpecialtyFeeRepository(ds,sr);
    InvoiceRepository ir=new InvoiceRepository(ds,ar,ur);
    UserFactory f=new UserFactory(); Specialty gm=new Specialty(1,"General Medicine"); sr.save(gm);
    User rec=f.createUser("RECEPTIONIST","R1","r1","recep123",null,null); ur.save(rec);
    Doctor doc=(Doctor)f.createUser("DOCTOR","Dr Sara","dsara","doctor123",gm,"MON,TUE,WED,THU,FRI,SAT,SUN 00:00-23:59"); ur.save(doc);
    User ph=f.createUser("SUPPORT","Imran","imran","pharma123",null,null); ((SupportStaff)ph).setJobTitle("Pharmacist"); ur.save(ph);
    User lab=f.createUser("SUPPORT","Lab","lab","labtech123",null,null); ur.save(lab);
    User ph2=f.createUser("SUPPORT","Zed","zed","pharma1234",null,"Pharmacist"); check(ph2.canDispense(),"job title from Manage Users box makes a pharmacist");
    ph2.updateProfile(null,""); check(ph2.canDispense(),"empty box keeps the title");
    check(ph.canDispense()&&ph.canManageStock()&&"PHARMACIST".equals(ph.getScreenKey()),"pharmacist capabilities");
    check(!lab.canDispense()&&"SUPPORT".equals(lab.getScreenKey()),"other support staff have none");
    PharmacyService ps=new PharmacyService(mr,smr,dr,rxr,ds::transaction); BillingService bs=new BillingService(ir,fr,dr,ar);
    Medicine para=ps.addMedicine("Paracetamol 500mg",2,100,20,ph); ps.addMedicine("Amoxicillin 500mg",18,10,10,ph); ps.addMedicine("Amoxicillin 250mg",12,50,10,ph);
    expect(()->ps.addMedicine("paracetamol 500MG",2,1,1,ph),"duplicate medicine rejected");
    // visit
    Patient p=new Patient(1,"Ali",30,"Male","03001234567","Street 1"); pr.save(p);
    Appointment ap=p.bookAppointment(doc,LocalDate.now(),LocalTime.of(10,0),(Receptionist)rec); ar.save(ap);
    Consultation c=ap.recordConsultation("f","Flu","",null); ap.markCompleted(); cr.save(c);
    Prescription rx=c.createPrescription(); rx.addItem("Paracetamol","500mg",3,5); rxr.save(rx);   // 15 units
    var plan=ps.plan(rx); check(plan.get(0).ok()&&plan.get(0).quantity()==15,"plan matches 'Paracetamol' to Paracetamol 500mg, 15 units");
    // billing rules
    check(bs.findUnbilled(LocalDate.now()).size()==1,"visit is waiting for a bill");
    expect(()->bs.createInvoice(ap,0,false,rec),"no fee set -> rejected");
    fr.save(new SpecialtyFee(gm,1500));
    expect(()->bs.createInvoice(ap,0,false,rec),"undispensed prescription blocks bill");
    expect(()->bs.createInvoice(ap,25,true,rec),"discount over 20% rejected");
    expect(()->ps.dispense(rx,rec),"receptionist cannot dispense");
    expect(()->ps.dispense(rx,lab),"other support cannot dispense");
    Dispensing d=ps.dispense(rx,ph); check(para.getStock()==85&&d.getTotal()==30,"dispensed: stock 85, total Rs 30");
    check(smr.findByMedicine(para.getMedicineId()).size()==2,"history: opening + dispensed");
    expect(()->ps.dispense(rx,ph),"cannot dispense twice");
    check(ps.findPending().isEmpty(),"no pending prescriptions");
    Invoice inv=bs.createInvoice(ap,10,false,rec);
    check(inv.getSubtotal()==1530&&inv.getDiscountAmount()==153&&inv.getTotal()==1377,"invoice 1530 - 10% = 1377");
    check(bs.findUnbilled(LocalDate.now()).isEmpty(),"visit no longer unbilled");
    expect(()->bs.createInvoice(ap,0,false,rec),"second bill for same visit rejected");
    check(inv.getStatus()==InvoiceStatus.UNPAID,"unpaid");
    expect(()->bs.pay(inv,2000,PaymentMethod.CASH,rec),"overpayment rejected");
    bs.pay(inv,1000,PaymentMethod.CASH,rec); check(inv.getStatus()==InvoiceStatus.PARTIAL&&inv.getBalance()==377,"partial, balance 377");
    expect(()->bs.cancel(inv),"bill with payments cannot be cancelled");
    bs.pay(inv,377,PaymentMethod.MOBILE_WALLET,rec); check(inv.getStatus()==InvoiceStatus.PAID&&inv.getBalance()==0,"paid in full");
    expect(()->bs.pay(inv,1,PaymentMethod.CASH,rec),"no payment on paid bill");
    System.out.println(inv.generateReceipt().getText());
    // stock rules
    Medicine amox=mr.findByName("Amoxicillin 500mg");
    Appointment ap2=p.bookAppointment(doc,LocalDate.now(),LocalTime.of(11,0),(Receptionist)rec); ar.save(ap2);
    Consultation c2=ap2.recordConsultation("f","x","",null); ap2.markCompleted(); cr.save(c2);
    Prescription rx2=c2.createPrescription(); rx2.addItem("Amoxicillin","500mg",3,5); rx2.addItem("Cough","x",1,1); rxr.save(rx2);
    var p2=ps.plan(rx2); check(p2.get(0).status()==PharmacyService.LineStatus.SEVERAL_MATCHES,"'Amoxicillin' matches two -> blocked");
    check(p2.get(1).status()==PharmacyService.LineStatus.NOT_LISTED,"unknown medicine flagged");
    Prescription rx3=null;
    Appointment ap3=p.bookAppointment(doc,LocalDate.now(),LocalTime.of(12,0),(Receptionist)rec); ar.save(ap3);
    Consultation c3=ap3.recordConsultation("f","y","",null); ap3.markCompleted(); cr.save(c3); rx3=c3.createPrescription();
    rx3.addItem("Amoxicillin 500mg","500mg",3,5); rx3.addItem("Amoxicillin 500mg","500mg",1,2); rxr.save(rx3); // 15+2=17 > 10
    Prescription rxx=rx3; expect(()->ps.dispense(rxx,ph),"not enough stock -> nothing dispensed");
    check(amox.getStock()==10,"stock unchanged after refusal");
    ps.restock(amox,20,"delivery",ph); check(amox.getStock()==30,"restock to 30");
    ds.fail=true; expectFailure(()->ps.dispense(rxx,ph),"a database failure while giving medicines is reported"); ds.fail=false;
    check(amox.getStock()==30&&dr.findByPrescription(rxx)==null,"db failure rolls memory back");
    ps.dispense(rxx,ph); check(amox.getStock()==13,"dispensed 17 -> 13");
    expect(()->ps.writeOff(amox,5,"",ph),"write-off needs reason"); expect(()->ps.writeOff(amox,50,"expired",ph),"write-off over stock rejected");
    ps.writeOff(amox,3,"expired",ph); check(amox.getStock()==10&&amox.isLow(),"write-off 3 -> 10, low stock");
    Invoice cancelMe=bs.createInvoice(ap2,0,true,rec); bs.cancel(cancelMe); check(cancelMe.getStatus()==InvoiceStatus.CANCELLED&&cancelMe.getBalance()==0,"unpaid bill can be cancelled");
  }

    // ---- helper used by the audit and dashboard checks ----
    static void auditAndDashboard() {
        Fake ds = new Fake();
        SpecialtyRepository sr = new SpecialtyRepository(ds);
        UserRepository ur = new UserRepository(ds, sr);
        AuditRepository au = new AuditRepository(ds, ur);
        AuditService audit = new AuditService(au);
        UserFactory f = new UserFactory();
        User admin = f.createUser("ADMIN", "Admin", "admin", "admin123", null, null);
        ur.save(admin);
        audit.record(admin, "LOGIN", "ADMIN");
        audit.record(admin, "FEE_SET", "General Medicine Rs 1500 -> Rs 1800");
        audit.recordAnonymous("hacker", "LOGIN_FAILED", "Wrong username or password");
        audit.record(admin, "STOCK_WRITTEN_OFF", "x".repeat(400));
        check(au.findAll().size() == 4, "4 audit lines written");
        check(au.search(LocalDate.now(), LocalDate.now(), "", 100).size() == 4, "search by date finds all");
        check(au.search(LocalDate.now(), LocalDate.now(), "login_failed", 100).size() == 1, "search by text is not case sensitive");
        check(au.search(LocalDate.now().minusDays(5), LocalDate.now().minusDays(1), "", 100).isEmpty(), "search outside the dates is empty");
        check(au.search(LocalDate.now(), LocalDate.now(), "", 2).size() == 2, "limit is respected");
        check(au.search(LocalDate.now(), LocalDate.now(), "", 100).get(0).getDetails().length() <= 300, "long details are cut to 300");
        check(au.search(LocalDate.now(), LocalDate.now(), "hacker", 100).get(0).getUser() == null, "failed login has no user");
        // an audit problem must never stop the real work
        Fake broken = new Fake() {
            @Override public synchronized int update(String s, Object... p) { throw new RuntimeException("disk full"); }
        };
        AuditService safe = new AuditService(new AuditRepository(broken, ur));
        safe.record(admin, "LOGIN", "x");
        check(true, "audit failure does not stop the action");

        // dashboard over a small clinic
        PatientRepository pr = new PatientRepository(ds);
        AppointmentRepository ar = new AppointmentRepository(ds, pr, ur);
        QueueRepository qr = new QueueRepository(ds, ar, ur, new SymptomRepository(ds));
        ConsultationRepository cr = new ConsultationRepository(ds, ar);
        PrescriptionRepository rxr = new PrescriptionRepository(ds, cr);
        MedicineRepository mr = new MedicineRepository(ds);
        StockMovementRepository smr = new StockMovementRepository(ds, mr, ur);
        DispensingRepository dr = new DispensingRepository(ds, rxr, mr, ur);
        SpecialtyFeeRepository fr = new SpecialtyFeeRepository(ds, sr);
        InvoiceRepository ir = new InvoiceRepository(ds, ar, ur);
        RoomRepository rr = new RoomRepository(ds);
        RoomAssignmentRepository asr = new RoomAssignmentRepository(ds, rr, ur);
        DutyRepository dutyRepo = new DutyRepository(ds, ur, rr);
        DoctorRepository docRepo = new DoctorRepository(ds, ur);
        Specialty gm = new Specialty(1, "General Medicine");
        sr.save(gm);
        fr.save(new SpecialtyFee(gm, 2000));
        String days = "MON,TUE,WED,THU,FRI,SAT,SUN ";
        Doctor doc = (Doctor) f.createUser("DOCTOR", "Dr Sara", "dsara", "doctor123", gm, days + "00:00-23:59");
        ur.save(doc);
        User rec = f.createUser("RECEPTIONIST", "Hina", "hina", "recep123", null, null);
        ur.save(rec);
        User ph = f.createUser("SUPPORT", "Imran", "imran", "pharma123", null, "Pharmacist");
        ur.save(ph);
        rr.save(new Room(IdGenerator.next("room"), "101", "Consult 1", RoomType.CONSULTATION, 1));
        rr.save(new Room(IdGenerator.next("room"), "102", "Consult 2", RoomType.CONSULTATION, 1));
        RoomAllocator allocator = new RoomAllocator(rr, asr);
        allocator.autoAllocate(docRepo.findAll());
        RosterService roster = new RosterService(dutyRepo, rr, LocalTime.of(0, 0), LocalTime.of(23, 59));
        roster.generateWeek(LocalDate.now(), ur.findAll());
        PharmacyService pharmacy = new PharmacyService(mr, smr, dr, rxr, ds::transaction);
        BillingService billing = new BillingService(ir, fr, dr, ar);
        pharmacy.addMedicine("Paracetamol 500mg", 3, 5, 20, ph); // low on purpose
        pharmacy.addMedicine("Cetirizine 10mg", 6, 100, 20, ph);
        Patient p = new Patient(1, "Ali", 30, "Male", "03001234567", "Street 1");
        pr.save(p);
        LocalDate today = LocalDate.now();
        Appointment a1 = p.bookAppointment(doc, today, LocalTime.of(10, 0), (Receptionist) rec);
        ar.save(a1);
        Appointment a2 = p.bookAppointment(doc, today, LocalTime.of(11, 0), (Receptionist) rec);
        ar.save(a2);
        Consultation c = a1.recordConsultation("f", "Flu", "", null);
        a1.markCompleted();
        cr.save(c);
        Prescription rx = c.createPrescription();
        rx.addItem("Cetirizine", "10mg", 1, 5);
        rxr.save(rx);
        DashboardService dash = new DashboardService(ar, qr, ir, mr, dutyRepo, rr, docRepo, roster, pharmacy);
        DashboardService.Snapshot s = dash.snapshot(LocalDateTime.now());
        check(s.visitsToday() == 2 && s.completedToday() == 1 && s.bookedToday() == 1, "dashboard counts visits: 2 today, 1 done, 1 booked");
        check(s.prescriptionsWaiting() == 1, "dashboard: 1 prescription waiting at the pharmacy");
        check(s.lowStock().size() == 1 && s.lowStock().get(0).medicine().startsWith("Paracetamol"), "dashboard: Paracetamol is low");
        check(s.consultationRoomsActive() == 2 && s.roomsInUseToday() == 1, "dashboard: 1 of 2 consultation rooms in use");
        check(s.onDutyNow().stream().anyMatch(d -> d.staff().equals("Dr Sara") && d.room().equals("101")), "dashboard: doctor on duty in room 101");
        check(s.collectedLastSevenDays().size() == 7 && s.collectedToday() == 0, "dashboard: 7 days of money, nothing collected yet");
        pharmacy.dispense(rx, ph);
        Invoice inv = billing.createInvoice(a1, 0, false, rec);
        billing.pay(inv, 1000, PaymentMethod.CASH, rec);
        s = dash.snapshot(LocalDateTime.now());
        check(s.billedToday() == 2030 && s.collectedToday() == 1000 && s.unpaidBalance() == 1030 && s.unpaidBills() == 1,
                "dashboard money: billed 2030 (2000 fee + 5 x Rs 6 medicine), collected 1000, unpaid 1030");
        check(s.collectedLastSevenDays().get(6).amount() == 1000, "dashboard chart: today's bar is 1000");
        check(s.prescriptionsWaiting() == 0, "dashboard: no prescription waiting after dispensing");
        billing.pay(inv, 1030, PaymentMethod.CARD, rec);
        s = dash.snapshot(LocalDateTime.now());
        check(s.unpaidBills() == 0 && s.collectedToday() == 2030, "dashboard: all paid, collected 2030");
    }
}
