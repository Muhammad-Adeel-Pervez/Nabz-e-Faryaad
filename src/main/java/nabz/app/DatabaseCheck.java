package nabz.app;

import nabz.repository.DataSource;
import nabz.repository.DatabaseInitializer;

/** Run this file once to check the database connection and create the tables. */
public class DatabaseCheck {
    private static final String[] TABLES = {
            "SPECIALTY", "CLINIC", "APP_USER", "PATIENT", "APPOINTMENT", "RESCHEDULE_RECORD",
            "QUEUE_ENTRY", "SYMPTOM", "TRIAGE_RULE", "SYMPTOM_ASSESSMENT", "ASSESSMENT_SYMPTOM",
            "EMERGENCY_OVERRIDE", "CONSULTATION", "PRESCRIPTION", "PRESCRIPTION_ITEM", "ANALYTICAL_REPORT"};

    public static void main(String[] args) {
        DataSource ds = DataSource.fromConfig();
        ds.connect();
        System.out.println("Connected to the database.");
        boolean created = DatabaseInitializer.ensureSchema(ds);
        System.out.println(created ? "Tables were created." : "Tables already exist.");
        for (String table : TABLES) {
            int rows = ds.query("SELECT COUNT(*) AS c FROM " + table, rs -> rs.getInt("c")).get(0);
            System.out.println("  " + table + ": " + rows + " rows");
        }
        ds.close();
        System.out.println("All 16 tables are ready.");
    }
}
