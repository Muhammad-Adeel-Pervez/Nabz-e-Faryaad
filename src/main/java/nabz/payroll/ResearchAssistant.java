package nabz.payroll;

public class ResearchAssistant extends Employee {
    private double researchFund;
    private double overtime;

    public ResearchAssistant(int empNo, String name, String address, String city,
                             double salary, String jobTitle,
                             double researchFund, double overtime) {
        super(empNo, name, address, city, salary, jobTitle);
        this.researchFund = researchFund;
        this.overtime = overtime;
    }

    @Override
    public String getCategory() { return "Research Assistant"; }

    // A research assistant has no pension, so we return 0.
    @Override
    public double getPension() { return 0; }

    // The research fund is only for research work, so it is not part of the pay.
    @Override
    public double calculateGrossSalary() {
        return getSalary() + overtime;
    }

    @Override
    public double calculateNetSalary() {
        return calculateGrossSalary();
    }

    @Override
    public void displayDetails() {
        super.displayDetails();
        System.out.println("Research Fund: " + money(researchFund));
        System.out.println("Overtime: " + money(overtime));
        System.out.println("Gross Salary: " + money(calculateGrossSalary()));
        System.out.println("Net Salary: " + money(calculateNetSalary()));
    }
}
