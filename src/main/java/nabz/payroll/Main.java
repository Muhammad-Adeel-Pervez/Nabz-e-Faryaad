package nabz.payroll;

/** Runner: creates the view and the controller, then adds the sample employees. */
public class Main {
    public static void main(String[] args) {
        EmployeeView view = new EmployeeView();
        EmployeeController controller = new EmployeeController(view);

        // 4 Faculty
        controller.addEmployee(new Faculty(1, "Umar Ali", "House 12, F-8", "Islamabad",
                450000, "Professor", 40000, 95000, 10000, 75000));
        controller.addEmployee(new Faculty(2, "Sana Malik", "House 4, G-10", "Islamabad",
                380000, "Associate Professor", 30000, 120000, 8000, 50000)); // 120,000 is cut to 115,000
        controller.addEmployee(new Faculty(3, "Bilal Hussain", "Street 7, Satellite Town", "Rawalpindi",
                300000, "Assistant Professor", 22000, 80000, 6000, 40000));
        controller.addEmployee(new Faculty(4, "Ayesha Khan", "House 9, I-8", "Islamabad",
                250000, "Lecturer", 15000, 70000, 5000, 30000));

        // 2 Staff
        controller.addEmployee(new Staff(5, "Muhammad Ahmad", "House 21, E-11", "Islamabad",
                120000, "Office Manager", 8000, 60000, 4000, 45000));      // 45,000 is cut to 40,000
        controller.addEmployee(new Staff(6, "Hina Raza", "Street 3, Bahria Town", "Rawalpindi",
                90000, "Accountant", 5000, 50000, 3000, 20000));

        // 3 Research Assistants
        controller.addEmployee(new ResearchAssistant(7, "Zain Abbas", "House 15, H-13", "Islamabad",
                70000, "Research Assistant", 25000, 8000));
        controller.addEmployee(new ResearchAssistant(8, "Maryam Siddiqui", "House 8, D-12", "Islamabad",
                65000, "Research Assistant", 20000, 5000));
        controller.addEmployee(new ResearchAssistant(9, "Hamza Tariq", "Street 11, Chaklala", "Rawalpindi",
                60000, "Research Assistant", 18000, 6000));

        controller.showAllEmployees();
    }
}
