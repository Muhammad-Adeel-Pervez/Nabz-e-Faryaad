package nabz.payroll;

/**
 * Parent class for all clinic employees.
 * It is abstract, so we can only create Faculty, Staff or ResearchAssistant objects.
 */
public abstract class Employee {
    private int empNo;
    private String name;
    private String address;
    private String city;
    private double salary;
    private String jobTitle;

    public Employee(int empNo, String name, String address, String city,
                    double salary, String jobTitle) {
        this.empNo = empNo;
        this.name = name;
        this.address = address;
        this.city = city;
        this.salary = salary;
        this.jobTitle = jobTitle;
    }

    // These methods are different for every category, so each child must write its own.
    public abstract String getCategory();
    public abstract double calculateGrossSalary();
    public abstract double calculateNetSalary();
    public abstract double getPension();

    // This one has a normal version here. Faculty and Staff override it.
    public double getMedicalAllowance() {
        return 0;
    }

    // Common details. Every child calls this first and then adds its own lines.
    public void displayDetails() {
        System.out.println("Category: " + getCategory());
        System.out.println("Employee name: " + name);
        System.out.println("Job Title: " + jobTitle);
        System.out.println("Salary: " + money(salary));
    }

    protected static String money(double amount) {
        return String.format("%,.0f", amount);
    }

    public int getEmpNo() { return empNo; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public double getSalary() { return salary; }
    public String getJobTitle() { return jobTitle; }
}
