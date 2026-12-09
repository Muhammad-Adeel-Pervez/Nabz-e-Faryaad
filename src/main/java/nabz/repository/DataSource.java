package nabz.repository;

import nabz.exception.DataAccessException;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Wraps the database connection (Pure Fabrication).
 * Every other class in the project talks to the database only through this class.
 */
public class DataSource {
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    /** Turns one row of a ResultSet into an object. */
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private final String url;
    private final String user;
    private final String password;
    private Connection connection;
    private boolean connected;
    private int transactionDepth;

    public DataSource(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Reads db.properties from the working folder first, then from inside the project. */
    public static DataSource fromConfig() {
        Properties p = new Properties();
        try (InputStream in = openConfig()) {
            p.load(in);
        } catch (IOException e) {
            throw new DataAccessException("Cannot read db.properties", e);
        }
        return new DataSource(p.getProperty("db.url"), p.getProperty("db.user"), p.getProperty("db.password"));
    }

    private static InputStream openConfig() throws IOException {
        File local = new File("db.properties");
        if (local.exists()) {
            return new FileInputStream(local);
        }
        InputStream in = DataSource.class.getResourceAsStream("/db.properties");
        if (in == null) {
            throw new IOException("db.properties not found");
        }
        return in;
    }

    public synchronized void connect() {
        try {
            connection = DriverManager.getConnection(url, user, password);
            connection.setAutoCommit(true);
            connected = true;
        } catch (SQLException e) {
            connected = false;
            throw new DataAccessException("Cannot connect to the database: " + e.getMessage(), e);
        }
    }

    public synchronized boolean isConnected() {
        return connected;
    }

    private Connection conn() throws SQLException {
        if (!connected || connection == null || connection.isClosed()) {
            connect();
        }
        return connection;
    }

    /** Runs a simple query. The caller must close the ResultSet. */
    public synchronized ResultSet execute(String query) {
        try {
            Statement st = conn().createStatement();
            st.closeOnCompletion();
            return st.executeQuery(query);
        } catch (SQLException e) {
            throw new DataAccessException("Query failed: " + e.getMessage(), e);
        }
    }

    /** SELECT with parameters. Every row goes through the mapper. */
    public synchronized <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Query failed: " + e.getMessage(), e);
        }
    }

    /** INSERT, UPDATE, DELETE or DDL. Returns the number of rows changed. */
    public synchronized int update(String sql, Object... params) {
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Update failed: " + e.getMessage(), e);
        }
    }

    /** Runs the work as one transaction. If anything fails, everything is rolled back. */
    public synchronized void transaction(Runnable work) {
        try {
            Connection c = conn();
            if (transactionDepth == 0) {
                c.setAutoCommit(false);
            }
            transactionDepth++;
            try {
                work.run();
            } catch (RuntimeException e) {
                transactionDepth--;
                if (transactionDepth == 0) {
                    c.rollback();
                    c.setAutoCommit(true);
                }
                throw e;
            }
            transactionDepth--;
            if (transactionDepth == 0) {
                c.commit();
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Transaction failed: " + e.getMessage(), e);
        }
    }

    public synchronized void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // nothing more to do while closing
        }
        connected = false;
    }

    // ---------- helpers for the repositories ----------

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object v = params[i];
            int idx = i + 1;
            if (v == null) {
                ps.setNull(idx, Types.VARCHAR);
            } else if (v instanceof LocalDate d) {
                ps.setDate(idx, Date.valueOf(d));
            } else if (v instanceof LocalDateTime t) {
                ps.setTimestamp(idx, Timestamp.valueOf(t));
            } else if (v instanceof LocalTime t) {
                ps.setString(idx, t.format(HHMM));
            } else if (v instanceof Boolean b) {
                ps.setInt(idx, b ? 1 : 0);
            } else if (v instanceof Enum<?> e) {
                ps.setString(idx, e.name());
            } else {
                ps.setObject(idx, v);
            }
        }
    }

    public static LocalDate readDate(ResultSet rs, String col) throws SQLException {
        Date d = rs.getDate(col);
        return d == null ? null : d.toLocalDate();
    }

    public static LocalDateTime readDateTime(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toLocalDateTime();
    }

    public static LocalTime readTime(ResultSet rs, String col) throws SQLException {
        String s = rs.getString(col);
        return s == null ? null : LocalTime.parse(s);
    }

    public static boolean readBool(ResultSet rs, String col) throws SQLException {
        return rs.getInt(col) == 1;
    }

    /** Reads a number column that can be empty. Returns null when empty. */
    public static Integer readInt(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
