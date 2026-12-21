// HomeworkDAO: homework photos, the QR links that let a phone add them, the AI's verdict and the quiz.
// Queries that take a photo id check the owner through Task -> Subject.userId, like SubjectDAO does.
// Queries that take a task id expect the caller to have checked the task with TaskDAO.findOwned first.
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class HomeworkDAO extends BaseDAO {

    private static final String OWNED_PHOTO = "FROM HomeworkPhoto p JOIN Task t ON t.id = p.taskId "
            + "JOIN Subject s ON s.id = t.subjectId WHERE p.id = ? AND s.userId = ?";

    public HomeworkDAO(Connection con) {
        super(con);
    }

    // ---------- photos ----------

    public List<Integer> photoIds(int taskId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT id FROM HomeworkPhoto WHERE taskId = ? ORDER BY id", taskId);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) ids.add(rs.getInt(1));
        }
        return ids;
    }

    public List<byte[]> photos(int taskId) throws SQLException {
        List<byte[]> list = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT image FROM HomeworkPhoto WHERE taskId = ? ORDER BY id", taskId);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(rs.getBytes(1));
        }
        return list;
    }

    public int photoCount(int taskId) throws SQLException {
        return (int) number("SELECT COUNT(*) FROM HomeworkPhoto WHERE taskId = ?", taskId);
    }

    /** The JPEG, or null if the photo doesn't exist or belongs to someone else. */
    public byte[] photo(int photoId, int userId) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT p.image " + OWNED_PHOTO, photoId, userId);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getBytes(1) : null;
        }
    }

    public void addPhoto(int taskId, byte[] jpeg, Instant now) throws SQLException {
        update("INSERT INTO HomeworkPhoto (taskId, image, createdAt) VALUES (?, ?, ?)", taskId, jpeg, now);
    }

    public void deletePhoto(int photoId, int userId) throws SQLException {
        update("DELETE p " + OWNED_PHOTO, photoId, userId);
    }

    // ---------- QR links ----------

    /** A link for this task that still works for at least half its life, or null. */
    public String reusableLink(int taskId, Instant notBefore) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT token FROM PhotoLink WHERE taskId = ? AND expiresAt > ? "
                + "ORDER BY expiresAt DESC LIMIT 1", taskId, notBefore); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    public void addLink(String token, int taskId, Instant expiresAt, Instant now) throws SQLException {
        update("DELETE FROM PhotoLink WHERE expiresAt < ?", now); // tidy up old codes
        update("INSERT INTO PhotoLink (token, taskId, expiresAt) VALUES (?, ?, ?)", token, taskId, expiresAt);
    }

    /** The task a QR link belongs to, or null if the link is unknown or expired. */
    public Integer taskForLink(String token, Instant now) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT taskId FROM PhotoLink WHERE token = ? AND expiresAt > ?", token, now);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : null;
        }
    }

    // ---------- AI verdict ----------

    public boolean isVerified(int taskId) throws SQLException {
        return number("SELECT COUNT(*) FROM HomeworkCheck WHERE taskId = ? AND verified = 1", taskId) > 0;
    }

    /** The AI's last reason, or null if the homework was never checked. */
    public String checkReason(int taskId) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT reason FROM HomeworkCheck WHERE taskId = ?", taskId);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    public void saveCheck(int taskId, boolean verified, String reason, Instant now) throws SQLException {
        update("INSERT INTO HomeworkCheck (taskId, verified, reason, checkedAt) VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE verified = VALUES(verified), reason = VALUES(reason), checkedAt = VALUES(checkedAt)",
                taskId, verified, reason, now);
    }

    // ---------- quiz ----------

    /** The quiz JSON, or null if there is no quiz yet. */
    public String quizJson(int taskId) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT questions FROM HomeworkQuiz WHERE taskId = ?", taskId);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    /** The score of the one attempt, or null if the quiz is not taken (or doesn't exist). */
    public Integer quizScore(int taskId) throws SQLException {
        try (PreparedStatement ps = prepare("SELECT score FROM HomeworkQuiz WHERE taskId = ?", taskId);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            int score = rs.getInt(1);
            return rs.wasNull() ? null : score;
        }
    }

    /** INSERT IGNORE: a double click can't make two quizzes. */
    public void addQuiz(int taskId, String questionsJson) throws SQLException {
        update("INSERT IGNORE INTO HomeworkQuiz (taskId, questions) VALUES (?, ?)", taskId, questionsJson);
    }

    /** Records the one attempt. False if it was already taken (so XP can't be earned twice). */
    public boolean finishQuiz(int taskId, int score, Instant now) throws SQLException {
        return update("UPDATE HomeworkQuiz SET score = ?, takenAt = ? WHERE taskId = ? AND score IS NULL",
                score, now, taskId) == 1;
    }
}
