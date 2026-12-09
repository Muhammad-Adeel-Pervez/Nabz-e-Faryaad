package nabz.domain;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class Clinic {
    private final int clinicId;
    private final String clinicName;
    private final String address;
    private final LocalTime openTime;
    private final LocalTime closeTime;
    private final List<User> employees = new ArrayList<>();

    public Clinic(int clinicId, String clinicName, String address, LocalTime openTime, LocalTime closeTime) {
        this.clinicId = clinicId;
        this.clinicName = clinicName;
        this.address = address;
        this.openTime = openTime;
        this.closeTime = closeTime;
    }

    public void addEmployee(User user) {
        if (!employees.contains(user)) {
            employees.add(user);
        }
    }

    public int getClinicId() { return clinicId; }
    public String getClinicName() { return clinicName; }
    public String getAddress() { return address; }
    public LocalTime getOpenTime() { return openTime; }
    public LocalTime getCloseTime() { return closeTime; }
    public List<User> getEmployees() { return new ArrayList<>(employees); }
}
