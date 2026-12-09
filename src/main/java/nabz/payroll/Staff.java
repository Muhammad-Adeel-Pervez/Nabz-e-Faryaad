package nabz.payroll;

public class Staff extends Employee {
    public static final double MAX_MEDICAL_ALLOWANCE = 115000; // per year
    public static final double MAX_BONUS = 40000;              // per year

    private double tax;
    private double medicalAllowance;
    private double pension;
    private double bonus;

    public Staff(int empNo, String name, String address, String city,
                 double salary, String jobTitle,
                 double tax, double medicalAllowance, double pension, double bonus) {
        super(empNo, name, address, city, salary, jobTitle);
        this.tax = tax;
        this.medicalAllowance = Math.min(medicalAllowance, MAX_MEDICAL_ALLOWANCE);
        this.pension = pension;
        this.bonus = Math.min(bonus, MAX_BONUS);
    }

    @Override
    public String getCategory() { return "Staff"; }

    @Override
    public double getMedicalAllowance() { return medicalAllowance; }

    @Override
    public double getPension() { return pension; }

    @Override
    public double calculateGrossSalary() {
        return getSalary() + medicalAllowance + bonus;
    }

    @Override
    public double calculateNetSalary() {
        return calculateGrossSalary() - tax - pension;
    }

    @Override
    public void displayDetails() {
        super.displayDetails();
        System.out.println("Medical Allowance: " + money(medicalAllowance));
        System.out.println("Bonus: " + money(bonus));
        System.out.println("Gross Salary: " + money(calculateGrossSalary()));
        System.out.println("Tax: " + money(tax));
        System.out.println("Net Salary: " + money(calculateNetSalary()));
        System.out.println("Pension: " + money(pension));
    }
}
