package nabz.service;

import nabz.domain.*;
import nabz.exception.ValidationException;
import nabz.repository.AppointmentRepository;
import nabz.repository.DispensingRepository;
import nabz.repository.InvoiceRepository;
import nabz.repository.SpecialtyFeeRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Makes bills and takes payments (Pure Fabrication).
 * Rules: only a completed visit is billed, once; the consultation fee is the fee of the doctor's specialty;
 * medicines are billed from what the pharmacist really gave; the discount is at most 20 percent;
 * a payment is never more than the balance.
 */
public class BillingService {
    public static final int MAX_DISCOUNT_PERCENT = 20;

    private final InvoiceRepository invoiceRepo;
    private final SpecialtyFeeRepository feeRepo;
    private final DispensingRepository dispensingRepo;
    private final AppointmentRepository appointmentRepo;

    public BillingService(InvoiceRepository invoiceRepo, SpecialtyFeeRepository feeRepo, DispensingRepository dispensingRepo,
                          AppointmentRepository appointmentRepo) {
        this.invoiceRepo = invoiceRepo;
        this.feeRepo = feeRepo;
        this.dispensingRepo = dispensingRepo;
        this.appointmentRepo = appointmentRepo;
    }

    /** Completed visits of a day that have no bill yet. */
    public List<Appointment> findUnbilled(LocalDate date) {
        List<Appointment> list = new ArrayList<>();
        for (Appointment a : appointmentRepo.findByDate(date)) {
            if (a.getStatus() == AppointmentStatus.COMPLETED && a.getConsultation() != null
                    && invoiceRepo.findByAppointment(a.getAppointmentId()) == null) {
                list.add(a);
            }
        }
        list.sort(Comparator.comparing(Appointment::getScheduledTime));
        return list;
    }

    /** Consultation fee of the doctor, or -1 if the admin has not set a fee for the specialty. */
    public long consultationFee(Doctor doctor) {
        SpecialtyFee fee = feeRepo.findFor(doctor.getSpecialty());
        return fee == null ? -1 : fee.getFee();
    }

    /** The medicines given for this visit, or null if there is no prescription or it was not given yet. */
    public Dispensing findDispensing(Appointment a) {
        Consultation c = a.getConsultation();
        return c == null || c.getPrescription() == null ? null : dispensingRepo.findByPrescription(c.getPrescription());
    }

    /** True if a prescription with medicines exists but the pharmacist has not given it yet. */
    public boolean hasUndispensedPrescription(Appointment a) {
        Consultation c = a.getConsultation();
        return c != null && c.getPrescription() != null && !c.getPrescription().getItems().isEmpty()
                && dispensingRepo.findByPrescription(c.getPrescription()) == null;
    }

    public Invoice createInvoice(Appointment appointment, int discountPercent, boolean withoutMedicines, User by) {
        if (appointment == null) {
            throw new ValidationException("Please select a visit from the list.");
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED || appointment.getConsultation() == null) {
            throw new ValidationException("Only a completed visit can be billed.");
        }
        if (invoiceRepo.findByAppointment(appointment.getAppointmentId()) != null) {
            throw new ValidationException("This visit already has a bill.");
        }
        if (discountPercent < 0 || discountPercent > MAX_DISCOUNT_PERCENT) {
            throw new ValidationException("Discount must be from 0 to " + MAX_DISCOUNT_PERCENT + " percent.");
        }
        long fee = consultationFee(appointment.getDoctor());
        if (fee < 0) {
            throw new ValidationException("No consultation fee is set for " + appointment.getDoctor().getSpecialty()
                    + ". Ask the admin to set it in Fees.");
        }
        if (!withoutMedicines && hasUndispensedPrescription(appointment)) {
            throw new ValidationException("The medicines of this visit were not given by the pharmacy yet. "
                    + "Send the patient to the pharmacy, or tick 'Bill without medicines'.");
        }
        Invoice invoice = new Invoice(IdGenerator.next("invoice"), appointment, LocalDateTime.now(), discountPercent, by);
        invoice.addLine("Consultation - " + appointment.getDoctor().getName() + " (" + appointment.getDoctor().getSpecialty() + ")", 1, fee);
        Dispensing d = findDispensing(appointment);
        if (d != null && !withoutMedicines) {
            for (DispensedItem i : d.getItems()) {
                invoice.addLine("Medicine - " + i.getMedicine().getName(), i.getQuantity(), i.getUnitPrice());
            }
        }
        invoiceRepo.save(invoice);
        return invoice;
    }

    public Payment pay(Invoice invoice, long amount, PaymentMethod method, User by) {
        if (invoice == null) {
            throw new ValidationException("Please select a bill.");
        }
        int paymentId = IdGenerator.next("payment");
        List<Payment> before = invoice.getPayments();
        Payment p = invoice.addPayment(paymentId, amount, method, LocalDateTime.now(), by);
        try {
            invoiceRepo.save(invoice);
        } catch (RuntimeException e) {
            rebuild(invoice, before);
            throw e;
        }
        return p;
    }

    public void cancel(Invoice invoice) {
        if (invoice == null) {
            throw new ValidationException("Please select a bill.");
        }
        invoice.cancel();
        try {
            invoiceRepo.save(invoice);
        } catch (RuntimeException e) {
            invoice.restoreCancelled(false);
            throw e;
        }
    }

    public List<Invoice> findInvoices(LocalDate from, LocalDate to) {
        return invoiceRepo.findBetween(from, to);
    }

    /** Undo after a failed save: the invoice object keeps only the payments it had before. */
    private void rebuild(Invoice invoice, List<Payment> keep) {
        invoice.clearPayments();
        keep.forEach(invoice::restorePayment);
    }
}
