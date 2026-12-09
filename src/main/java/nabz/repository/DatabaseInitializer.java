package nabz.repository;

import nabz.exception.DataAccessException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Creates all tables from schema.sql the first time the app runs. */
public final class DatabaseInitializer {
    private DatabaseInitializer() {
    }

    /** Returns true if the tables had to be created. */
    public static boolean ensureSchema(DataSource ds) {
        if (tablesExist(ds)) {
            return false;
        }
        for (String statement : readStatements()) {
            ds.update(statement);
        }
        return true;
    }

    /**
     * Creates the tables of the clinic management extension (schema_clinic.sql) that are missing.
     * Tables that already exist are left alone, so a database from an older version keeps all its data.
     */
    public static void ensureClinicExtensions(DataSource ds) {
        java.util.regex.Pattern name = java.util.regex.Pattern.compile("CREATE\\s+TABLE\\s+(\\w+)", java.util.regex.Pattern.CASE_INSENSITIVE);
        for (String statement : readStatements("/schema_clinic.sql")) {
            java.util.regex.Matcher m = name.matcher(statement);
            if (m.find() && !tableExists(ds, m.group(1))) {
                ds.update(statement);
            }
        }
    }

    /**
     * Older databases only allow four roles in APP_USER. This lets them also have the role SUPPORT
     * (pharmacist, lab technician...). If it fails, the old behaviour stays and only adding support staff is refused.
     */
    public static void ensureSupportRole(DataSource ds) {
        try {
            List<String[]> constraints = ds.query("SELECT c.constraint_name, c.search_condition FROM user_constraints c "
                            + "JOIN user_cons_columns cc ON cc.constraint_name = c.constraint_name "
                            + "WHERE c.table_name = 'APP_USER' AND c.constraint_type = 'C' AND cc.column_name = 'USER_ROLE'",
                    rs -> new String[]{rs.getString(1), rs.getString(2)});
            for (String[] c : constraints) {
                String condition = c[1] == null ? "" : c[1].toUpperCase();
                if (condition.contains("DOCTOR") && !condition.contains("SUPPORT")) {
                    ds.update("ALTER TABLE APP_USER DROP CONSTRAINT " + c[0]);
                    ds.update("ALTER TABLE APP_USER ADD CONSTRAINT chk_app_user_role CHECK "
                            + "(user_role IN ('ADMIN','NURSE','RECEPTIONIST','DOCTOR','SUPPORT'))");
                }
            }
        } catch (DataAccessException e) {
            System.err.println("Could not update the role check of APP_USER: " + e.getMessage());
        }
    }

    private static boolean tableExists(DataSource ds, String table) {
        try {
            ds.query("SELECT 1 FROM " + table + " WHERE 1 = 0", rs -> 1);
            return true;
        } catch (DataAccessException e) {
            return false;
        }
    }

    private static boolean tablesExist(DataSource ds) {
        try {
            ds.query("SELECT 1 FROM APP_USER WHERE 1 = 0", rs -> 1);
            return true;
        } catch (DataAccessException e) {
            return false;
        }
    }

    private static List<String> readStatements() {
        return readStatements("/schema.sql");
    }

    private static List<String> readStatements(String resource) {
        List<String> statements = new ArrayList<>();
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new DataAccessException(resource + " not found", null);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder current = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                current.append(line).append("\n");
                if (trimmed.endsWith(";")) {
                    String sql = current.toString().trim();
                    statements.add(sql.substring(0, sql.length() - 1));
                    current.setLength(0);
                }
            }
        } catch (IOException e) {
            throw new DataAccessException("Cannot read " + resource, e);
        }
        return statements;
    }
}
