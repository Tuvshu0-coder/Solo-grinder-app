// SnapServlet: the phone side of homework photos. The phone has no login: the token in the QR code
// (made by HomeworkServlet) is the key, and it only works for one task and a few minutes.
//   GET  /snap/TOKEN         the camera page
//   POST /snap/TOKEN         one JPEG as the raw request body (shrunk on the phone first)
//   GET  /snap/TOKEN/count   how many photos the task has; the desktop page polls this
// AuthFilter lets /snap/* through without a login cookie.
package servlet;

import java.time.Instant;

import dao.HomeworkDAO;
import dao.TaskDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.TaskStatus;
import util.DBManager;
import util.Rules;

@WebServlet("/snap/*")
public class SnapServlet extends BaseServlet {

    @Override
    protected void get(HttpServletRequest req, HttpServletResponse res) throws Exception {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        boolean count = path.endsWith("/count");
        String token = count ? path.substring(1, path.length() - "/count".length()) : path.substring(Math.min(1, path.length()));
        Integer taskId = DBManager.read(con -> new HomeworkDAO(con).taskForLink(token, Instant.now()));

        if (count) {
            res.setContentType("text/plain");
            res.setHeader("Cache-Control", "no-store");
            if (taskId == null) res.setStatus(HttpServletResponse.SC_GONE);
            else res.getWriter().print((int) DBManager.read(con -> new HomeworkDAO(con).photoCount(taskId)));
            return;
        }
        if (taskId != null) {
            req.setAttribute("title", DBManager.read(con -> new TaskDAO(con).findById(taskId)).getTitle());
            req.setAttribute("token", token);
            req.setAttribute("maxPhotos", Rules.MAX_PHOTOS);
        }
        render(req, res, "snap");
    }

    @Override
    protected void post(HttpServletRequest req, HttpServletResponse res) throws Exception {
        String token = req.getPathInfo() == null ? "" : req.getPathInfo().substring(1);
        Instant now = Instant.now();
        byte[] jpeg = req.getInputStream().readNBytes(Rules.MAX_PHOTO_BYTES + 1);
        String err = jpeg.length > Rules.MAX_PHOTO_BYTES ? "This photo is too big."
                : jpeg.length < 3 || (jpeg[0] & 0xFF) != 0xFF || (jpeg[1] & 0xFF) != 0xD8 ? "Only JPEG photos can be sent."
                : null;
        if (err == null) {
            err = DBManager.transaction(con -> { // transaction: count + insert can't race past MAX_PHOTOS
                HomeworkDAO hw = new HomeworkDAO(con);
                Integer taskId = hw.taskForLink(token, now);
                if (taskId == null) return "This QR code has expired. Show a new one on your computer.";
                if (new TaskDAO(con).findById(taskId).getStatus() == TaskStatus.DONE) return "This task is already done.";
                if (hw.photoCount(taskId) >= Rules.MAX_PHOTOS) return "At most " + Rules.MAX_PHOTOS + " photos per task.";
                hw.addPhoto(taskId, jpeg, now);
                return null;
            });
        }
        res.setContentType("text/plain; charset=UTF-8");
        if (err != null) {
            res.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            res.getWriter().print(err);
        } else {
            res.getWriter().print("ok");
        }
    }
}
