import java.util.ArrayList;
import java.util.List;

/**
 * Represents a single student and the list of scores they have been given.
 * Average / highest / lowest are derived on demand from the scores list,
 * which satisfies the "calculate average, highest and lowest" requirement
 * using a plain ArrayList rather than storing pre-computed values.
 */
public class Student {

    private int id;
    private String name;
    private String rollNumber;
    private List<ScoreEntry> scores = new ArrayList<>();

    public Student() {
    }

    public Student(int id, String name, String rollNumber) {
        this.id = id;
        this.name = name;
        this.rollNumber = rollNumber;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public List<ScoreEntry> getScores() {
        return scores;
    }

    public void setScores(List<ScoreEntry> scores) {
        this.scores = scores;
    }

    /** Average of this student's own scores. Returns 0 when there are none. */
    public double getAverage() {
        if (scores.isEmpty()) {
            return 0.0;
        }
        double sum = 0;
        for (ScoreEntry s : scores) {
            sum += s.getScore();
        }
        return sum / scores.size();
    }

    /** Highest individual score this student has. Returns 0 when there are none. */
    public double getHighest() {
        if (scores.isEmpty()) {
            return 0.0;
        }
        double max = Double.NEGATIVE_INFINITY;
        for (ScoreEntry s : scores) {
            if (s.getScore() > max) {
                max = s.getScore();
            }
        }
        return max;
    }

    /** Lowest individual score this student has. Returns 0 when there are none. */
    public double getLowest() {
        if (scores.isEmpty()) {
            return 0.0;
        }
        double min = Double.POSITIVE_INFINITY;
        for (ScoreEntry s : scores) {
            if (s.getScore() < min) {
                min = s.getScore();
            }
        }
        return min;
    }
}
