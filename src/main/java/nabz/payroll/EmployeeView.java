package nabz.payroll;

import java.util.List;

/** Boundary / View: it only shows things on the screen. */
public class EmployeeView {
    public void showAll(List<Employee> employees) {
        for (Employee e : employees) {
            e.displayDetails();   // polymorphism: each object runs its own version
            System.out.println("------------------------------------");
        }
    }

    public void showSummary(int count, double totalNet) {
        System.out.println("Total employees: " + count);
        System.out.println("Total net salary: " + String.format("%,.0f", totalNet));
    }
}
