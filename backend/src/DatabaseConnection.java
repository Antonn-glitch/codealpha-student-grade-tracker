import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens JDBC connections to the PostgreSQL database.
 *
 * IMPORTANT: edit URL / USER / PASSWORD below to match your local
 * PostgreSQL setup, or override them with the environment variables
 * DB_URL, DB_USER, DB_PASSWORD (handy for not committing secrets).
 *
 * The PostgreSQL driver is loaded by name only (Class.forName), so this
 * class compiles with the plain JDK - you only need the postgresql-*.jar
 * on the CLASSPATH when you actually RUN the program.
 */
public class DatabaseConnection {

    private static final String URL =
            System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/student_tracker");
    private static final String USER =
            System.getenv().getOrDefault("DB_USER", "postgres");
    private static final String PASSWORD =
            System.getenv().getOrDefault("DB_PASSWORD", "Harry");

    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "PostgreSQL JDBC driver not found on the classpath. " +
                    "Download postgresql-<version>.jar and add it with -cp", e);
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
