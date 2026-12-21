// HomeworkServlet: the desktop side of a HOMEWORK task's photos, AI check and quiz.
//   GET  /homework?id=TASK            photos, the QR code for the phone, the AI verdict and the quiz
//   GET  /homework/photo?id=PHOTO     one photo (JPEG)
//   POST /homework/delete-photo       remove a bad shot
//   POST /homework/check              ask the AI: is this homework finished? (needed before "Done")
//   POST /homework/quiz               make the quiz (only after the homework is verified)
//   POST /homework/quiz/answer        the one attempt: +5 XP per right answer
// The phone side (no login, QR token) is SnapServlet.
package servlet;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import dao.HomeworkDAO;
import dao.TaskDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.QuizQuestion;
import model.Task;
import model.TaskType;
import model.XpSource;
import service.AiService;
import service.AiService.AiException;
import service.AiService.Verdict;
import service.GameService;
import util.DBManager;
import util.Rules;

@WebServlet({"/homework", "/homework/photo", "/homework/delete-photo", "/homework/check", "/homework/quiz",
        "/homework/quiz/answer"})
public class HomeworkServlet extends BaseServlet {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected void get(HttpServletRequest req, HttpServletResponse res) throws Exception {
        int userId = user(req).getId();
        if (req.getServletPath().equals("/homework/photo")) {
            byte[] jpeg = DBManager.read(con -> new HomeworkDAO(con).photo(num(req, "id"), userId));
            if (jpeg == null) {
                res.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            res.setContentType("image/jpeg");
            res.setHeader("Cache-Control", "private, max-age=86400"); // a photo never changes
            res.getOutputStream().write(jpeg);
            return;
        }

        Task task = homeworkTask(req, res);
        if (task == null) return;
        Instant now = Instant.now();
        String token = DBManager.read(con -> {
            HomeworkDAO hw = new HomeworkDAO(con);
            boolean verified = hw.isVerified(task.getId());
            req.setAttribute("photoIds", hw.photoIds(task.getId()));
            req.setAttribute("verified", verified);
            req.setAttribute("reason", hw.checkReason(task.getId()));
            String quiz = hw.quizJson(task.getId());
            req.setAttribute("quiz", quiz == null ? null : QuizQuestion.listFromJson(quiz));
            req.setAttribute("quizScore", hw.quizScore(task.getId()));
            if (verified || task.isDone()) return null; // no more photos needed: no QR code
            // reuse a code that still has at least half its time left, so the QR doesn't change on every refresh
            String t = hw.reusableLink(task.getId(), now.plus(Rules.PHOTO_LINK_TTL.dividedBy(2)));
            if (t == null) {
                byte[] b = new byte[32];
                RANDOM.nextBytes(b);
                t = HexFormat.of().formatHex(b);
                hw.addLink(t, task.getId(), now.plus(Rules.PHOTO_LINK_TTL), now);
            }
            return t;
        });
        if (token != null) {
            String phoneUrl = phoneBase(req) + "/snap/" + token;
            req.setAttribute("token", token);
            req.setAttribute("phoneUrl", phoneUrl);
            req.setAttribute("qrSvg", qrSvg(phoneUrl));
        }
        req.setAttribute("task", task);
        req.setAttribute("maxPhotos", Rules.MAX_PHOTOS);
        req.setAttribute("quizXp", Rules.QUIZ_XP_PER_CORRECT);
        req.setAttribute("quizSize", Rules.QUIZ_SIZE);
        req.setAttribute("linkMinutes", Rules.PHOTO_LINK_TTL.toMinutes());
        render(req, res, "homework");
    }

    @Override
    protected void post(HttpServletRequest req, HttpServletResponse res) throws Exception {
        int userId = user(req).getId();
        if (req.getServletPath().equals("/homework/delete-photo")) {
            DBManager.read(con -> {
                new HomeworkDAO(con).deletePhoto(num(req, "photoId"), userId);
                return null;
            });
            back(req, res, "/homework?id=" + num(req, "id"), "msg", "Photo removed.");
            return;
        }
        Task task = homeworkTask(req, res);
        if (task == null) return;
        String page = "/homework?id=" + task.getId();
        switch (req.getServletPath()) {
            case "/homework/check" -> check(req, res, task, page);
            case "/homework/quiz" -> makeQuiz(req, res, task, page);
            default -> answerQuiz(req, res, task, page, userId);
        }
    }

    private void check(HttpServletRequest req, HttpServletResponse res, Task task, String page) throws Exception {
        List<byte[]> photos = DBManager.read(con -> new HomeworkDAO(con).photos(task.getId()));
        if (photos.isEmpty()) {
            back(req, res, page, "err", "Add at least one photo of your homework first.");
            return;
        }
        Verdict v;
        try {
            v = AiService.checkHomework(task, photos); // outside any transaction: it takes seconds
        } catch (AiException e) {
            back(req, res, page, "err", e.getMessage());
            return;
        }
        DBManager.read(con -> {
            new HomeworkDAO(con).saveCheck(task.getId(), v.done(), v.reason(), Instant.now());
            return null;
        });
        if (v.done()) back(req, res, page, "msg", "Homework verified ✓ " + v.reason());
        else back(req, res, page, "err", "Not verified yet: " + v.reason());
    }

    private void makeQuiz(HttpServletRequest req, HttpServletResponse res, Task task, String page) throws Exception {
        record State(boolean verified, boolean hasQuiz, List<byte[]> photos) {}
        State s = DBManager.read(con -> {
            HomeworkDAO hw = new HomeworkDAO(con);
            boolean verified = hw.isVerified(task.getId());
            boolean hasQuiz = hw.quizJson(task.getId()) != null;
            return new State(verified, hasQuiz, verified && !hasQuiz ? hw.photos(task.getId()) : List.of());
        });
        if (!s.verified()) {
            back(req, res, page, "err", "The quiz opens after your homework is verified.");
            return;
        }
        if (s.hasQuiz()) {
            go(req, res, page + "#quiz");
            return;
        }
        List<QuizQuestion> quiz;
        try {
            quiz = AiService.makeQuiz(task, s.photos());
        } catch (AiException e) {
            back(req, res, page, "err", e.getMessage());
            return;
        }
        DBManager.read(con -> {
            new HomeworkDAO(con).addQuiz(task.getId(), QuizQuestion.toJson(quiz));
            return null;
        });
        go(req, res, page + "#quiz");
    }

    private void answerQuiz(HttpServletRequest req, HttpServletResponse res, Task task, String page, int userId)
            throws Exception {
        Instant now = Instant.now();
        int[] result = DBManager.transaction(con -> { // {correct, xp granted}, or null if already taken
            HomeworkDAO hw = new HomeworkDAO(con);
            String json = hw.quizJson(task.getId());
            if (json == null) return null;
            List<QuizQuestion> quiz = QuizQuestion.listFromJson(json);
            int correct = 0;
            for (int i = 0; i < quiz.size(); i++) if (num(req, "a" + i) == quiz.get(i).getAnswer()) correct++;
            if (!hw.finishQuiz(task.getId(), correct, now)) return null; // one attempt only
            GameService game = new GameService(con);
            int granted = game.grantXp(userId, correct * Rules.QUIZ_XP_PER_CORRECT, XpSource.QUIZ, task.getId(), now);
            game.updateLevel(userId);
            return new int[] {correct, granted};
        });
        if (result == null) {
            back(req, res, page, "err", "This quiz was already taken.");
            return;
        }
        String capped = result[1] < result[0] * Rules.QUIZ_XP_PER_CORRECT ? " (daily 400 XP cap reached)" : "";
        back(req, res, page + "#quiz", "msg",
                "Quiz: " + result[0] + "/" + Rules.QUIZ_SIZE + " right · +" + result[1] + " XP" + capped);
    }

    /** The user's HOMEWORK task from ?id=, or null after redirecting to /tasks with an error. */
    private static Task homeworkTask(HttpServletRequest req, HttpServletResponse res) throws Exception {
        int userId = user(req).getId();
        Task task = DBManager.read(con -> new TaskDAO(con).findOwned(num(req, "id"), userId));
        if (task == null || task.getType() != TaskType.HOMEWORK) {
            back(req, res, "/tasks", "err", "Homework task not found.");
            return null;
        }
        return task;
    }

    // ---------- the address the phone opens ----------

    /**
     * This site as the phone must reach it. "localhost" means "this PC" on the phone too, so it is
     * replaced by the PC's Wi-Fi/LAN address (or phoneHost= from db.properties if that guess is wrong).
     */
    private static String phoneBase(HttpServletRequest req) throws Exception {
        String host = DBManager.setting("phoneHost");
        if (host == null) {
            host = req.getServerName();
            if (host.equals("localhost") || host.startsWith("127.") || host.contains(":")) host = lanAddress();
        }
        return req.getScheme() + "://" + host + ":" + req.getServerPort() + req.getContextPath();
    }

    /** The PC's private IPv4 address: the adapter the internet goes through, else the most Wi-Fi-like one. */
    static String lanAddress() throws Exception {
        // "Connecting" UDP sends nothing; it only asks Windows which adapter it would use. That skips
        // VirtualBox/Hyper-V adapters (e.g. 192.168.56.1), which look like Wi-Fi but phones can't reach.
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName("8.8.8.8"), 80);
            InetAddress a = s.getLocalAddress();
            if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (IOException e) {
            // no internet route: fall back to scanning the adapters
        }
        String best = null;
        int bestRank = Integer.MAX_VALUE;
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                String ip = a.getHostAddress();
                int rank = ip.startsWith("192.168.") ? 0 : ip.startsWith("10.") ? 1 : 2;
                if (rank < bestRank) {
                    best = ip;
                    bestRank = rank;
                }
            }
        }
        return best == null ? "localhost" : best;
    }

    /** The QR code as an inline SVG: one path of black squares on a white background. */
    static String qrSvg(String text) throws Exception {
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, Map.of(EncodeHintType.MARGIN, 2));
        StringBuilder d = new StringBuilder();
        for (int y = 0; y < m.getHeight(); y++)
            for (int x = 0; x < m.getWidth(); x++)
                if (m.get(x, y)) d.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + m.getWidth() + " " + m.getHeight()
                + "\" shape-rendering=\"crispEdges\" role=\"img\" aria-label=\"QR code for your phone\">"
                + "<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path fill=\"#000\" d=\"" + d + "\"/></svg>";
    }
}
