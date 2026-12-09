package nabz.service;

import nabz.domain.Doctor;
import nabz.domain.QueueEntry;
import nabz.exception.ValidationException;
import nabz.domain.EmergencyOverride;
import nabz.repository.QueueRepository;

import java.time.LocalDate;
import java.util.*;

/**
 * Pure Fabrication: the clinic has no "Queue" in the domain model, so this class keeps the
 * token numbers, the order of patients and the waiting times.
 * Order inside one doctor's queue: emergency override first, then higher priority score, then earlier arrival.
 */
public class QueueManager {
    private final QueueRepository queueRepo;
    private final List<QueueEntry> waitingList = new ArrayList<>();
    private int tokenCounter;
    private LocalDate tokenDate;

    public QueueManager(QueueRepository queueRepo) {
        this.queueRepo = queueRepo;
    }

    /** Token numbers start from 1 each day. */
    public synchronized int nextToken() {
        LocalDate today = LocalDate.now();
        if (!today.equals(tokenDate)) {
            tokenDate = today;
            tokenCounter = queueRepo.findAll().stream()
                    .filter(q -> q.getArrivalTime().toLocalDate().equals(today))
                    .mapToInt(QueueEntry::getTokenNo).max().orElse(0);
        }
        return ++tokenCounter;
    }

    public synchronized void enqueue(QueueEntry entry) {
        if (!waitingList.contains(entry)) {
            waitingList.add(entry);
        }
    }

    public synchronized void remove(QueueEntry entry) {
        waitingList.remove(entry);
    }

    /** Sorts the waiting patients and gives each one a position inside the doctor's queue. */
    public synchronized void reorder() {
        waitingList.removeIf(q -> !q.isWaiting());
        for (QueueEntry q : queueRepo.findWaiting()) {
            if (!waitingList.contains(q)) {
                waitingList.add(q);
            }
        }
        Comparator<QueueEntry> overrideFirst = (a, b) -> {
            if (a.hasOverride() != b.hasOverride()) {
                return a.hasOverride() ? -1 : 1;
            }
            return a.hasOverride() ? a.getOverride().getOverrideTime().compareTo(b.getOverride().getOverrideTime()) : 0;
        };
        waitingList.sort(overrideFirst
                .thenComparing(Comparator.comparingInt(QueueEntry::getPriorityScore).reversed())
                .thenComparing(QueueEntry::getArrivalTime));
        Map<Integer, Integer> count = new HashMap<>();
        for (QueueEntry q : waitingList) {
            q.setQueuePosition(count.merge(q.getDoctor().getUserId(), 1, Integer::sum));
        }
    }

    public synchronized List<QueueEntry> getWaitingList() {
        reorder();
        return new ArrayList<>(waitingList);
    }

    public synchronized List<QueueEntry> getWaitingListFor(int doctorId) {
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry q : getWaitingList()) {
            if (q.getDoctor().getUserId() == doctorId) {
                list.add(q);
            }
        }
        return list;
    }

    public synchronized QueueEntry nextFor(int doctorId) {
        List<QueueEntry> list = getWaitingListFor(doctorId);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Minutes to wait = patients ahead x average consultation time (plus one if the doctor is busy now). */
    public synchronized int estimateWait(QueueEntry entry) {
        reorder();
        return waitFor(entry);
    }

    private int waitFor(QueueEntry entry) {
        Doctor doctor = entry.getDoctor();
        int ahead = entry.getQueuePosition() - 1 + (doctor.isBusy() ? 1 : 0);
        return Math.max(0, ahead) * doctor.getAvgConsultMinutes();
    }

    public synchronized Map<QueueEntry, Integer> estimateAllWaits() {
        reorder();
        Map<QueueEntry, Integer> waits = new LinkedHashMap<>();
        for (QueueEntry q : new ArrayList<>(waitingList)) {
            waits.put(q, waitFor(q));
        }
        return waits;
    }

    /** Text shown to the receptionist before the override is confirmed. */
    public synchronized String previewOverride(QueueEntry entry, String reason) {
        EmergencyOverride.checkReason(reason);
        if (!entry.isWaiting()) {
            throw new ValidationException("Only a waiting patient can be moved to the front.");
        }
        int ahead = (int) getWaitingListFor(entry.getDoctor().getUserId()).stream()
                .filter(q -> q != entry && (q.hasOverride() || q.getQueuePosition() < entry.getQueuePosition())).count();
        return "Move " + entry.getPatient().getName() + " (token " + entry.getTokenNo() + ") to the front of "
                + entry.getDoctor().getName() + "'s queue.\nPatients ahead now: " + ahead
                + "\nReason: " + reason.trim();
    }
}
