package nabz.repository;

import nabz.domain.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Saves bills, their lines and their payments (tables INVOICE, INVOICE_LINE, PAYMENT). */
public class InvoiceRepository extends BaseRepository<Invoice> {
    private final AppointmentRepository appointmentRepo;
    private final UserRepository userRepo;

    public InvoiceRepository(DataSource ds, AppointmentRepository appointmentRepo, UserRepository userRepo) {
        super(ds);
        this.appointmentRepo = appointmentRepo;
        this.userRepo = userRepo;
    }

    @Override protected int idOf(Invoice i) { return i.getInvoiceId(); }

    @Override
    protected void persist(Invoice i) {
        int id = i.getInvoiceId();
        upsert("UPDATE INVOICE SET invoice_no = ?, appointment_id = ?, created_at = ?, discount_percent = ?, is_cancelled = ?, created_by = ? WHERE invoice_id = ?",
                new Object[]{i.getInvoiceNo(), i.getAppointment().getAppointmentId(), i.getCreatedAt(), i.getDiscountPercent(),
                        i.isCancelled(), i.getCreatedBy().getUserId(), id},
                "INSERT INTO INVOICE (invoice_id, invoice_no, appointment_id, created_at, discount_percent, is_cancelled, created_by) VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{id, i.getInvoiceNo(), i.getAppointment().getAppointmentId(), i.getCreatedAt(), i.getDiscountPercent(),
                        i.isCancelled(), i.getCreatedBy().getUserId()});
        dataSource.update("DELETE FROM INVOICE_LINE WHERE invoice_id = ?", id);
        int no = 1;
        for (InvoiceLine l : i.getLines()) {
            dataSource.update("INSERT INTO INVOICE_LINE (invoice_id, line_no, description, quantity, unit_price) VALUES (?, ?, ?, ?, ?)",
                    id, no++, l.getDescription(), l.getQuantity(), l.getUnitPrice());
        }
        dataSource.update("DELETE FROM PAYMENT WHERE invoice_id = ?", id);
        for (Payment p : i.getPayments()) {
            dataSource.update("INSERT INTO PAYMENT (payment_id, invoice_id, amount, method, paid_at, received_by) VALUES (?, ?, ?, ?, ?, ?)",
                    p.getPaymentId(), id, p.getAmount(), p.getMethod(), p.getPaidAt(), p.getReceivedBy().getUserId());
        }
    }

    @Override
    protected void remove(int id) {
        dataSource.update("DELETE FROM PAYMENT WHERE invoice_id = ?", id);
        dataSource.update("DELETE FROM INVOICE_LINE WHERE invoice_id = ?", id);
        dataSource.update("DELETE FROM INVOICE WHERE invoice_id = ?", id);
    }

    @Override
    public void load() {
        records.clear();
        for (Invoice i : dataSource.query("SELECT * FROM INVOICE ORDER BY invoice_id", rs -> {
            Appointment a = appointmentRepo.findById(rs.getInt("appointment_id"));
            User by = userRepo.findById(rs.getInt("created_by"));
            if (a == null || by == null) {
                return null;
            }
            Invoice inv = new Invoice(rs.getInt("invoice_id"), a, DataSource.readDateTime(rs, "created_at"),
                    rs.getInt("discount_percent"), by);
            inv.restoreCancelled(DataSource.readBool(rs, "is_cancelled"));
            return inv;
        })) {
            if (i != null) {
                records.put(i.getInvoiceId(), i);
            }
        }
        dataSource.query("SELECT * FROM INVOICE_LINE ORDER BY invoice_id, line_no", rs -> {
            Invoice inv = records.get(rs.getInt("invoice_id"));
            if (inv != null) {
                inv.addLine(rs.getString("description"), rs.getInt("quantity"), rs.getLong("unit_price"));
            }
            return 1;
        });
        dataSource.query("SELECT * FROM PAYMENT ORDER BY payment_id", rs -> {
            Invoice inv = records.get(rs.getInt("invoice_id"));
            User by = userRepo.findById(rs.getInt("received_by"));
            if (inv != null && by != null) {
                inv.restorePayment(new Payment(rs.getInt("payment_id"), rs.getLong("amount"),
                        PaymentMethod.valueOf(rs.getString("method")), DataSource.readDateTime(rs, "paid_at"), by));
                IdGenerator.seed("payment", rs.getInt("payment_id"));
            }
            return 1;
        });
        seedIds("invoice");
    }

    public Invoice findByAppointment(int appointmentId) {
        return records.values().stream().filter(i -> i.getAppointment().getAppointmentId() == appointmentId).findFirst().orElse(null);
    }

    /** Bills made from one date to another (both included), newest first. */
    public List<Invoice> findBetween(LocalDate from, LocalDate to) {
        List<Invoice> list = new ArrayList<>();
        for (Invoice i : records.values()) {
            LocalDate d = i.getCreatedAt().toLocalDate();
            if (!d.isBefore(from) && !d.isAfter(to)) {
                list.add(i);
            }
        }
        list.sort(Comparator.comparing(Invoice::getCreatedAt).reversed());
        return list;
    }
}
