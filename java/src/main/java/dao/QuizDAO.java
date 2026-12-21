// QuizDAO: the AI quizzes. Every query includes userId, so nobody can see or answer someone else's.
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ai.QuizJson;
import model.Quiz;

public class QuizDAO extends BaseDAO {

    private static final String SELECT = "SELECT q.*, s.name AS subjectName FROM Quiz q JOIN Subject s ON s.id = q.subjectId ";

    public QuizDAO(Connection con) {
        super(con);
    }

    /** Saves a new OPEN quiz; questionsJson comes from QuizJson.toJson. Returns its id. */
    public int insert(int userId, int subjectId, String topic, String questionsJson, Instant now) throws SQLException {
        return insert("INSERT INTO Quiz (userId, subjectId, topic, questions, createdAt) VALUES (?, ?, ?, ?, ?)",
                userId, subjectId, topic, questionsJson, now);
    }

    /** How many quizzes the student started since `since` (for the daily limit). */
    public int countSince(int userId, Instant since) throws SQLException {
        return (int) number("SELECT COUNT(*) FROM Quiz WHERE userId = ? AND createdAt >= ?", userId, since);
    }

    /** The student's own quiz, or null. */
    public Quiz findOwned(int id, int userId) throws SQLException {
        try (PreparedStatement ps = prepare(SELECT + "WHERE q.id = ? AND q.userId = ?", id, userId);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? map(rs) : null;
        }
    }

    /** The student's latest quizzes, newest first. */
    public List<Quiz> findRecent(int userId, int limit) throws SQLException {
        List<Quiz> list = new ArrayList<>();
        try (PreparedStatement ps = prepare(SELECT + "WHERE q.userId = ? ORDER BY q.createdAt DESC LIMIT ?", userId, limit);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    /**
     * Marks an OPEN quiz DONE. Returns false if it was already DONE (sent twice), so XP is never given twice.
     * answers = the picked option per question, e.g. "0,2,1,3,0" (-1 = left empty).
     */
    public boolean finish(int id, int userId, String answers, int score, int xpEarned) throws SQLException {
        return update("UPDATE Quiz SET status = 'DONE', answers = ?, score = ?, xpEarned = ? "
                + "WHERE id = ? AND userId = ? AND status = 'OPEN'", answers, score, xpEarned, id, userId) == 1;
    }

    private static Quiz map(ResultSet rs) throws SQLException {
        int score = rs.getInt("score");
        Integer scoreOrNull = rs.wasNull() ? null : score;
        return new Quiz(rs.getInt("id"), rs.getInt("subjectId"), rs.getString("subjectName"), rs.getString("topic"),
                QuizJson.fromJson(rs.getString("questions")), parseAnswers(rs.getString("answers")),
                "DONE".equals(rs.getString("status")), scoreOrNull, rs.getInt("xpEarned"), instant(rs, "createdAt"));
    }

    private static List<Integer> parseAnswers(String s) {
        if (s == null || s.isBlank()) return null;
        List<Integer> list = new ArrayList<>();
        for (String part : s.split(",")) list.add(Integer.parseInt(part.strip()));
        return list;
    }
}
