package nabz.service;

import nabz.domain.*;
import nabz.repository.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Collects the numbers for the admin dashboard from all parts of the clinic (Pure Fabrication).
 * It only reads. It never changes anything.
 */
public class DashboardService {
    public record DayAmount(LocalDate date, long amount) {
    }

    public record DutyLine(String staff, String role, String duty, String room, String time) {
    }

    public record LowStock(String medicine, int stock, int reorderLevel) {
    }

    /** All numbers of one moment. */
    public record Snapshot(int visitsToday, int bookedToday, int checkedInToday, int completedToday, int walkInsToday, int waitingInQueue,
                           long billedToday, long collectedToday, long unpaidBalance, int unpaidBills,
                           List<DayAmount> collectedLastSevenDays, List<LowStock> lowStock, List<DutyLine> onDutyNow,
                           int roomsInUseToday, int consultationRoomsActive, int prescriptionsWaiting, int coverageGapsThisWeek) {
    }

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final AppointmentRepository appointmentRepo;
    private final QueueRepository queueRepo;
    private final InvoiceRepository invoiceRepo;
    private final MedicineRepository medicineRepo;
    private final DutyRepository dutyRepo;
    private final RoomRepository roomRepo;
    private final DoctorRepository doctorRepo;
    private final RosterService rosterService;
    private final PharmacyService pharmacyService;

    public DashboardService(AppointmentRepository appointmentRepo, QueueRepository queueRepo, InvoiceRepository invoiceRepo,
                            MedicineRepository medicineRepo, DutyRepository dutyRepo, RoomRepository roomRepo,
                            DoctorRepository doctorRepo, RosterService rosterService, PharmacyService pharmacyService) {
        this.appointmentRepo = appointmentRepo;
        this.queueRepo = queueRepo;
        this.invoiceRepo = invoiceRepo;
        this.medicineRepo = medicineRepo;
        this.dutyRepo = dutyRepo;
        this.roomRepo = roomRepo;
        this.doctorRepo = doctorRepo;
        this.rosterService = rosterService;
        this.pharmacyService = pharmacyService;
    }

    public Snapshot snapshot(LocalDateTime now) {
        LocalDate today = now.toLocalDate();

        int visits = 0, booked = 0, checkedIn = 0, completed = 0, walkIns = 0;
        for (Appointment a : appointmentRepo.findByDate(today)) {
            if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.RESCHEDULED) {
                continue; // these visits do not happen on this day
            }
            visits++;
            if (a.isWalkIn()) walkIns++;
            switch (a.getStatus()) {
                case BOOKED -> booked++;
                case CHECKED_IN, IN_PROGRESS -> checkedIn++;
                case COMPLETED -> completed++;
                default -> { }
            }
        }

        long billed = 0, collected = 0, unpaid = 0;
        int unpaidBills = 0;
        List<DayAmount> week = new ArrayList<>();
        long[] perDay = new long[7];
        for (Invoice i : invoiceRepo.findAll()) {
            if (i.isCancelled()) {
                continue;
            }
            if (i.getCreatedAt().toLocalDate().equals(today)) {
                billed += i.getTotal();
            }
            if (i.getBalance() > 0) {
                unpaid += i.getBalance();
                unpaidBills++;
            }
            for (Payment p : i.getPayments()) {
                long daysAgo = today.toEpochDay() - p.getPaidAt().toLocalDate().toEpochDay();
                if (daysAgo == 0) collected += p.getAmount();
                if (daysAgo >= 0 && daysAgo < 7) perDay[(int) (6 - daysAgo)] += p.getAmount();
            }
        }
        for (int i = 0; i < 7; i++) {
            week.add(new DayAmount(today.minusDays(6 - i), perDay[i]));
        }

        List<LowStock> low = new ArrayList<>();
        for (Medicine m : medicineRepo.findAllSorted()) {
            if (m.isActive() && m.isLow()) {
                low.add(new LowStock(m.getName(), m.getStock(), m.getReorderLevel()));
            }
        }

        List<DutyLine> onDuty = new ArrayList<>();
        LocalTime time = now.toLocalTime();
        for (Duty d : dutyRepo.findBetween(today, today)) {
            if (!time.isBefore(d.getStart()) && time.isBefore(d.getEnd())) {
                onDuty.add(new DutyLine(d.getStaff().getName(), d.getStaff().getRole(), d.getName(),
                        d.getRoom() == null ? "" : d.getRoom().getRoomNo(), d.getStart().format(HHMM) + "-" + d.getEnd().format(HHMM)));
            }
        }
        onDuty.sort(Comparator.comparing(DutyLine::role).thenComparing(DutyLine::staff));

        int roomsInUse = 0;
        String dayCode = RoomAssignment.DAY_CODES.get(today.getDayOfWeek().getValue() - 1);
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (Doctor d : doctorRepo.findAll()) {
            RoomAssignment ra = d.getRoomAssignment(dayCode);
            if (ra != null) {
                used.add(ra.getRoom().getRoomId());
            }
        }
        roomsInUse = used.size();
        int activeConsultationRooms = (int) roomRepo.findAll().stream()
                .filter(r -> r.isActive() && r.getType() == RoomType.CONSULTATION).count();

        int gaps = rosterService.findGaps(today).size();
        return new Snapshot(visits, booked, checkedIn, completed, walkIns, queueRepo.findWaiting().size(),
                billed, collected, unpaid, unpaidBills, week, low, onDuty, roomsInUse, activeConsultationRooms,
                pharmacyService.findPending().size(), gaps);
    }
}
