// QuizServlet: the AI quiz page and its actions.
//   GET  /quiz            the "new quiz" form and the latest quizzes
//   GET  /quiz?id=N       one quiz: the questions while OPEN, the results once DONE
//   POST /quiz/new        subject + topic + homework photo -> Gemini writes 5 questions
//   POST /quiz/submit     grade the answers on the server and give XP
//
// The right answers never reach the page before the quiz is sent in, and a quiz can be sent in once.
package servlet;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ai.AiException;
import ai.GeminiQuizGenerator;
import ai.ImageType;
import ai.QuizGenerator;
import dao.QuizDAO;
import dao.SubjectDAO;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import model.Quiz;
import model.AiQuizQuestion;
import model.Subject;
import service.GameException;
import service.QuizService;
import service.QuizService.QuizResult;
import util.DBManager;
import util.Rules;

@WebServlet({"/quiz", "/quiz/new", "/quiz/submit"})
@MultipartConfig(maxFileSize = Rules.QUIZ_IMAGE_MAX_BYTES, maxRequestSize = Rules.QUIZ_IMAGE_MAX_BYTES + 64 * 1024)
public class QuizServlet extends BaseServlet {

    private static final int RECENT = 10;
    private static final int TOPIC_MAX = 100;

    /** Made on first use, then shared: it holds the connection to Google. */
    private static volatile QuizGenerator generator;

    private static QuizGenerator generator() throws AiException {
        if (generator == null) {
            synchronized (QuizServlet.class) {
                if (generator == null) generator = GeminiQuizGenerator.fromEnvironment();
            }
        }
        return generator;
    }

    @Override
    protected void get(HttpServletRequest req, HttpServletResponse res) throws Exception {
        if (!req.getServletPath().equals("/quiz")) {
            go(req, res, "/quiz");
            return;
        }
        int userId = user(req).getId();
        int id = num(req, "id");
        Instant now = Instant.now();

        boolean found = DBManager.read(con -> {
            if (id != Integer.MIN_VALUE) {
                Quiz quiz = new QuizDAO(con).findOwned(id, userId);
                if (quiz == null) return false;
                req.setAttribute("quiz", quiz);
            }
            req.setAttribute("subjects", new SubjectDAO(con).findByUser(userId));
            req.setAttribute("recent", new QuizDAO(con).findRecent(userId, RECENT));
            req.setAttribute("leftToday", Math.max(0, Rules.QUIZ_PER_DAY - new QuizService(con).startedToday(userId, now)));
            return true;
        });
        if (!found) {
            back(req, res, "/quiz", "err", "Quiz not found.");
            return;
        }
        req.setAttribute("perDay", Rules.QUIZ_PER_DAY);
        req.setAttribute("xpPerRight", Rules.AI_QUIZ_XP_PER_CORRECT);
        req.setAttribute("maxMb", Rules.QUIZ_IMAGE_MAX_BYTES / (1024 * 1024));
        render(req, res, "quiz");
    }

    @Override
    protected void post(HttpServletRequest req, HttpServletResponse res) throws Exception {
        if (req.getServletPath().equals("/quiz/submit")) submit(req, res);
        else create(req, res);
    }

    private void create(HttpServletRequest req, HttpServletResponse res) throws Exception {
        int userId = user(req).getId();
        Instant now = Instant.now();

        int subjectId;
        String topic;
        byte[] image;
        try {
            subjectId = num(req, "subjectId");
            topic = str(req, "topic");
            image = readPhoto(req.getPart("photo"));
        } catch (IllegalStateException e) { // Tomcat: the upload is bigger than @MultipartConfig allows
            back(req, res, "/quiz", "err", "The photo is too big. It must be " + Rules.QUIZ_IMAGE_MAX_BYTES / (1024 * 1024) + " MB or less.");
            return;
        }

        String mimeType = image == null ? null : ImageType.detect(image);
        String err = topic.isEmpty() || topic.length() > TOPIC_MAX ? "Topic must be 1–" + TOPIC_MAX + " characters."
                : image == null ? "Add a photo of your homework."
                : mimeType == null ? "The photo must be a JPG, PNG, WEBP or HEIC picture."
                : null;
        if (err != null) {
            back(req, res, "/quiz", "err", err);
            return;
        }

        // 1. Rules first (own subject, daily limit), so a refused quiz never calls the AI.
        Subject subject;
        try {
            subject = DBManager.read(con -> {
                try {
                    new QuizService(con).checkCanStart(userId, subjectId, now);
                } catch (GameException e) {
                    throw new RuleBroken(e);
                }
                return new SubjectDAO(con).findByUser(userId).stream()
                        .filter(s -> s.getId() == subjectId).findFirst().orElseThrow();
            });
        } catch (RuleBroken e) {
            back(req, res, "/quiz", "err", e.getCause().getMessage());
            return;
        }

        // 2. The AI, outside any transaction: it can take several seconds.
        List<AiQuizQuestion> questions;
        try {
            questions = generator().generate(subject.getName(), topic, image, mimeType);
        } catch (AiException e) {
            back(req, res, "/quiz", "err", e.getMessage());
            return;
        }

        // 3. Save it (the daily limit is checked again, in case two tabs sent at once).
        int quizId;
        try {
            quizId = DBManager.transaction(con -> {
                try {
                    return new QuizService(con).save(userId, subjectId, topic, questions, now);
                } catch (GameException e) {
                    throw new RuleBroken(e);
                }
            });
        } catch (RuleBroken e) {
            back(req, res, "/quiz", "err", e.getCause().getMessage());
            return;
        }
        back(req, res, "/quiz?id=" + quizId, "msg", "Your quiz is ready. Good luck!");
    }

    private void submit(HttpServletRequest req, HttpServletResponse res) throws Exception {
        int userId = user(req).getId();
        int quizId = num(req, "id");
        List<Integer> answers = new ArrayList<>();
        for (int i = 0; i < Rules.QUIZ_QUESTIONS; i++) {
            int a = num(req, "a" + i);
            answers.add(a == Integer.MIN_VALUE ? -1 : a);
        }

        QuizResult r;
        try {
            r = DBManager.transaction(con -> {
                try {
                    return new QuizService(con).submit(userId, quizId, answers, Instant.now());
                } catch (GameException e) {
                    throw new RuleBroken(e);
                }
            });
        } catch (RuleBroken e) {
            back(req, res, "/quiz?id=" + quizId, "err", e.getCause().getMessage());
            return;
        }

        List<String> parts = new ArrayList<>();
        parts.add(r.score() + "/" + r.total() + " right · +" + r.granted() + " XP");
        if (r.granted() < r.baseXp()) parts.add("daily 400 XP cap reached, " + (r.baseXp() - r.granted()) + " XP cut");
        if (!r.achievements().isEmpty()) parts.add("Achievement: " + String.join(", ", r.achievements()));
        if (r.leveledUpTo() != null) parts.add("LEVEL UP → " + r.leveledUpTo() + "!");
        if (r.leveledUpTo() != null) celebrate(req, res, "/quiz?id=" + quizId, "level", String.join(" · ", parts));
        else back(req, res, "/quiz?id=" + quizId, "msg", String.join(" · ", parts));
    }

    /** The uploaded photo's bytes, or null if none was chosen. */
    private static byte[] readPhoto(Part part) throws IOException {
        if (part == null || part.getSize() == 0) return null;
        try (InputStream in = part.getInputStream()) {
            return in.readAllBytes();
        }
    }

    /** Carries a GameException out of the DBManager lambda (a transaction then rolls back). */
    private static final class RuleBroken extends RuntimeException {
        RuleBroken(GameException cause) {
            super(cause);
        }
    }
}
