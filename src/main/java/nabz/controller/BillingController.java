package nabz.controller;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.service.AuditService;
import nabz.service.BillingService;

import java.time.LocalDate;
import java.util.List;

/** Billing and payments at the reception desk. */
public class BillingController {
    private final BillingService service;
    private final Session session;
    private final AuditService audit;

    public BillingController(BillingService service, Session session, AuditService audit) {
        this.audit = audit;
        this.service = service;
        this.session = session;
    }

    public List<Appointment> openBilling(LocalDate date) {
        session.currentAs(Receptionist.class);
        return service.findUnbilled(requireDate(date));
    }

    public List<Invoice> getInvoices(LocalDate date) {
        session.currentAs(Receptionist.class);
        return service.findInvoices(requireDate(date), requireDate(date));
    }

    /** Consultation fee for a visit, or -1 if no fee is set. */
    public long getConsultationFee(Appointment a) {
        session.currentAs(Receptionist.class);
        return service.consultationFee(a.getDoctor());
    }

    /** Short text about the medicines of a visit, for the list on the screen. */
    public String getMedicineStatus(Appointment a) {
        session.currentAs(Receptionist.class);
        Dispensing d = service.findDispensing(a);
        if (d != null) {
            return "Given, " + Money.format(d.getTotal());
        }
        return service.hasUndispensedPrescription(a) ? "Not given yet" : "No medicines";
    }

    public Invoice createInvoice(Appointment appointment, int discountPercent, boolean withoutMedicines) {
        Receptionist r = session.currentAs(Receptionist.class);
        Invoice invoice = service.createInvoice(appointment, discountPercent, withoutMedicines, r);
        audit.record(r, "INVOICE_CREATED", invoice.getInvoiceNo() + " " + Money.format(invoice.getTotal())
                + (discountPercent > 0 ? " (discount " + discountPercent + "%)" : ""));
        return invoice;
    }

    public Payment recordPayment(Invoice invoice, long amount, PaymentMethod method) {
        Receptionist r = session.currentAs(Receptionist.class);
        Payment payment = service.pay(invoice, amount, method, r);
        audit.record(r, "PAYMENT", invoice.getInvoiceNo() + " " + Money.format(amount) + " by " + method);
        return payment;
    }

    public void cancelInvoice(Invoice invoice) {
        session.currentAs(Receptionist.class);
        service.cancel(invoice);
        audit.record(session.getUser(), "INVOICE_CANCELLED", invoice.getInvoiceNo());
    }

    public Document getReceipt(Invoice invoice) {
        session.currentAs(Receptionist.class);
        if (invoice == null) {
            throw new ValidationException("Please select a bill.");
        }
        return invoice.generateReceipt();
    }

    private static LocalDate requireDate(LocalDate d) {
        if (d == null) {
            throw new ValidationException("Please choose a date.");
        }
        return d;
    }
}
