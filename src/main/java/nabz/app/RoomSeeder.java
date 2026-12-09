package nabz.app;

import nabz.domain.IdGenerator;
import nabz.domain.Room;
import nabz.domain.RoomType;
import nabz.repository.DoctorRepository;
import nabz.repository.RoomRepository;
import nabz.service.RoomAllocator;

/** Gives a new or older database its rooms and the first room allocation, so the demo works right away. */
final class RoomSeeder {
    private RoomSeeder() {
    }

    static void seedIfEmpty(RoomRepository roomRepo, RoomAllocator allocator, DoctorRepository doctorRepo) {
        if (!roomRepo.findAll().isEmpty()) {
            return;
        }
        Object[][] rooms = {
                {"101", "Consultation Room 1", RoomType.CONSULTATION, 1},
                {"102", "Consultation Room 2", RoomType.CONSULTATION, 1},
                {"103", "Consultation Room 3", RoomType.CONSULTATION, 1},
                {"104", "Consultation Room 4", RoomType.CONSULTATION, 1},
                {"105", "Consultation Room 5 (spare)", RoomType.CONSULTATION, 1},
                {"T1", "Triage Room", RoomType.TRIAGE, 0},
                {"P1", "Procedure Room", RoomType.PROCEDURE, 0}};
        for (Object[] r : rooms) {
            roomRepo.save(new Room(IdGenerator.next("room"), (String) r[0], (String) r[1], (RoomType) r[2], (Integer) r[3]));
        }
        allocator.autoAllocate(doctorRepo.findAll());
    }

    /** Makes the roster of this week and next week once, so the duty screens have something to show. */
    static void seedRoster(nabz.repository.DutyRepository dutyRepo, nabz.service.RosterService roster,
                           nabz.repository.UserRepository userRepo) {
        if (!dutyRepo.findAll().isEmpty()) {
            return;
        }
        try {
            roster.generateWeek(java.time.LocalDate.now(), userRepo.findAll());
            roster.generateWeek(java.time.LocalDate.now().plusWeeks(1), userRepo.findAll());
        } catch (RuntimeException e) {
            System.err.println("Could not make the first roster: " + e.getMessage());
        }
    }
}
