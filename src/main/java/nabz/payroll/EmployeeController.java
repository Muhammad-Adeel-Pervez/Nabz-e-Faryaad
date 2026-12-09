package nabz.payroll;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller: it receives the requests, creates the Employee objects (model)
 * and asks the view to show them.
 */
public class EmployeeController {
    private final List<Employee> employees = new ArrayList<>();   // one list for all types
    private final EmployeeView view;

    public EmployeeController(EmployeeView view) {
        this.view = view;
    }

    public void addEmployee(Employee employee) {   // accepts any child of Employee
        employees.add(employee);
    }

    public void showAllEmployees() {
        view.showAll(employees);
        double totalNet = 0;
        for (Employee e : employees) {
            totalNet += e.calculateNetSalary();   // polymorphism again
        }
        view.showSummary(employees.size(), totalNet);
    }
}
