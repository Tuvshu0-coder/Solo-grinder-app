// QuizService: the rules of the AI quiz. Making the questions (the slow AI call) happens BEFORE this,
// outside any transaction. This class only saves a quiz and grades it.
//
// Grading happens here on the server: the page never has the right answers, and a quiz can be sent in
// only once. The XP goes through GameService.grantXp(), so the 400 XP daily cap still holds.
package service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import ai.QuizJson;
import dao.QuizDAO;
import dao.SubjectDAO;
import dao.UserDAO;
import model.Quiz;
import model.AiQuizQuestion;
import model.XpSource;
import util.MnTime;
import util.Rules;

public class QuizService {

    /** What sending in a quiz gave: right answers, XP before and after the daily cap, level-up, achievements. */
    public record QuizResult(int score, int total, int baseXp, int granted, Integer leveledUpTo, List<String> achievements) {}

    private final QuizDAO quizzes;
    private final SubjectDAO subjects;
    private final UserDAO users;
    private final GameService game;

    public QuizService(Connection con) {
        quizzes = new QuizDAO(con);
        subjects = new SubjectDAO(con);
        users = new UserDAO(con);
        game = new GameService(con);
    }

    /** Quizzes the student started today (Mongolia time). */
    public int startedToday(int userId, Instant now) throws SQLException {
        return quizzes.countSince(userId, MnTime.dayStart(MnTime.dayKey(now)));
    }

    /** Checks the subject and today's limit before the AI is asked (so a refused quiz costs nothing). */
    public void checkCanStart(int userId, int subjectId, Instant now) throws SQLException, GameException {
        if (!subjects.isOwnedBy(subjectId, userId)) throw new GameException("Choose one of your subjects.");
        if (startedToday(userId, now) >= Rules.QUIZ_PER_DAY)
            throw new GameException("You've made " + Rules.QUIZ_PER_DAY + " quizzes today. Come back tomorrow!");
    }

    /** Saves the questions as a new OPEN quiz. Checks the limit again, inside the transaction. Returns its id. */
    public int save(int userId, int subjectId, String topic, List<AiQuizQuestion> questions, Instant now)
            throws SQLException, GameException {
        checkCanStart(userId, subjectId, now);
        return quizzes.insert(userId, subjectId, topic, QuizJson.toJson(questions), now);
    }

    /**
     * Grades the student's answers (answers.get(i) = the option picked for question i, -1 = none) and gives
     * Rules.AI_QUIZ_XP_PER_CORRECT per right answer. Must run inside a transaction.
     */
    public QuizResult submit(int userId, int quizId, List<Integer> answers, Instant now) throws SQLException, GameException {
        Quiz quiz = quizzes.findOwned(quizId, userId);
        if (quiz == null) throw new GameException("Quiz not found.");
        if (quiz.isDone()) throw new GameException("You already sent in this quiz.");

        List<AiQuizQuestion> questions = quiz.getQuestions();
        List<Integer> picked = new ArrayList<>();
        int score = 0;
        for (int i = 0; i < questions.size(); i++) {
            int a = i < answers.size() ? answers.get(i) : -1;
            if (a < 0 || a >= questions.get(i).getOptions().size()) a = -1;
            picked.add(a);
            if (a == questions.get(i).getCorrectIndex()) score++;
        }

        int startLevel = users.findById(userId).getLevelId();
        int baseXp = Rules.quizXp(score);
        int granted = game.grantXp(userId, baseXp, XpSource.AI_QUIZ, quizId, now);
        String answerText = picked.stream().map(String::valueOf).collect(Collectors.joining(","));
        if (!quizzes.finish(quizId, userId, answerText, score, granted))
            throw new GameException("You already sent in this quiz."); // rolls back the XP above

        List<String> unlocked = new ArrayList<>();
        Integer leveledUpTo = game.settleLevel(userId, startLevel, now, unlocked);
        return new QuizResult(score, questions.size(), baseXp, granted, leveledUpTo, unlocked);
    }
}
