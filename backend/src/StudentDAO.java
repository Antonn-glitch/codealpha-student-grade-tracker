import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * All database access (CRUD) for students and their scores.
 * Every method opens and closes its own connection (try-with-resources),
 * which is simple and fine for a console/desktop-scale app like this one.
 */
public class StudentDAO {

    public Student addStudent(String name, String rollNumber) throws SQLException {
        String sql = "INSERT INTO students (name, roll_number) VALUES (?, ?) RETURNING id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, rollNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Student(rs.getInt("id"), name, rollNumber);
                }
            }
        }
        throw new SQLException("Failed to insert student");
    }

    public boolean deleteStudent(int id) throws SQLException {
        String sql = "DELETE FROM students WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public Student getStudentById(int id) throws SQLException {
        String sql = "SELECT id, name, roll_number FROM students WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Student s = new Student(rs.getInt("id"), rs.getString("name"), rs.getString("roll_number"));
                    s.setScores(getScoresForStudent(id));
                    return s;
                }
            }
        }
        return null;
    }

    public List<Student> getAllStudents() throws SQLException {
        List<Student> students = new ArrayList<>();
        String sql = "SELECT id, name, roll_number FROM students ORDER BY id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                students.add(new Student(rs.getInt("id"), rs.getString("name"), rs.getString("roll_number")));
            }
        }
        for (Student s : students) {
            s.setScores(getScoresForStudent(s.getId()));
        }
        return students;
    }

    public List<ScoreEntry> getScoresForStudent(int studentId) throws SQLException {
        List<ScoreEntry> scores = new ArrayList<>();
        String sql = "SELECT id, student_id, subject, score FROM scores WHERE student_id = ? ORDER BY id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    scores.add(new ScoreEntry(
                            rs.getInt("id"),
                            rs.getInt("student_id"),
                            rs.getString("subject"),
                            rs.getDouble("score")));
                }
            }
        }
        return scores;
    }

    public ScoreEntry addScore(int studentId, String subject, double score) throws SQLException {
        String sql = "INSERT INTO scores (student_id, subject, score) VALUES (?, ?, ?) RETURNING id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setString(2, subject);
            ps.setDouble(3, score);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new ScoreEntry(rs.getInt("id"), studentId, subject, score);
                }
            }
        }
        throw new SQLException("Failed to insert score");
    }

    public boolean deleteScore(int scoreId) throws SQLException {
        String sql = "DELETE FROM scores WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, scoreId);
            return ps.executeUpdate() > 0;
        }
    }
}
