// AiService: the only class that talks to the AI (Google Gemini, free tier). Two jobs:
//   checkHomework() - do these notebook photos show finished homework?   -> Verdict
//   makeQuiz()      - a SIMPLE 5-question multiple-choice quiz about them -> List<QuizQuestion>
//
// Settings in db.properties:  aiKey=... (required)   aiModel=... (optional, default below).
// Switching to another AI later means changing only call() and the two prompts in this file.
//
// It never runs inside a DB transaction: an AI call takes seconds, and DBManager.transaction holds a lock.
package service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import model.QuizQuestion;
import model.Task;
import util.DBManager;
import util.Rules;

public final class AiService {

    private static final String DEFAULT_MODEL = "gemini-flash-latest";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    static final String BUSY = "AI is busy right now. Try again later.";

    /** The AI's answer to "is this homework finished?". reason is one short sentence for the student. */
    public record Verdict(boolean done, String reason) {}

    /** Any AI failure. Its message is safe to show to the student. */
    public static class AiException extends Exception {
        public AiException(String message) {
            super(message);
        }
    }

    private AiService() {}

    public static Verdict checkHomework(Task task, List<byte[]> photos) throws AiException {
        String prompt = """
                You check a student's homework from photos of their notebook.
                Subject: %s
                Task: %s
                The homework is usually written in Mongolian; for the English subject it is in English.
                Decide if the photos show this homework FINISHED: real handwritten work that fits the subject and task,
                with every visible exercise answered. Blank pages, unrelated pages or clearly unfinished work are NOT finished.
                Do not grade correctness strictly; check that the work was really done.
                Reply with JSON only: {"done": true or false, "reason": "one short sentence for the student,
                in the same language as the homework"}
                """.formatted(task.getSubjectName(), task.getTitle());
        return parseVerdict(call(prompt, photos));
    }

    public static List<QuizQuestion> makeQuiz(Task task, List<byte[]> photos) throws AiException {
        String prompt = """
                Make a SIMPLE quiz about the homework in these notebook photos, so the student can check they understood it.
                Subject: %s
                Task: %s
                Rules: exactly %d multiple-choice questions, each with exactly 4 short options and one correct answer.
                Keep the questions short and easy, about what is actually in the homework.
                Write in the same language as the homework (Mongolian, or English for the English subject).
                Reply with JSON only: [{"question": "...", "options": ["...", "...", "...", "..."], "answer": 0}]
                where "answer" is the index (0-3) of the correct option.
                """.formatted(task.getSubjectName(), task.getTitle(), Rules.QUIZ_SIZE);
        return parseQuiz(call(prompt, photos));
    }

    // ---------- reading the AI's JSON (package-private for AiServiceTest) ----------

    static Verdict parseVerdict(String json) throws AiException {
        try {
            JsonObject o = JsonParser.parseString(stripFences(json)).getAsJsonObject();
            String reason = o.has("reason") ? o.get("reason").getAsString().trim() : "";
            return new Verdict(o.get("done").getAsBoolean(), reason.isEmpty() ? "No reason given." : reason);
        } catch (RuntimeException e) {
            throw new AiException(BUSY); // the AI didn't follow the format
        }
    }

    static List<QuizQuestion> parseQuiz(String json) throws AiException {
        List<QuizQuestion> questions;
        try {
            questions = QuizQuestion.listFromJson(stripFences(json));
        } catch (RuntimeException e) {
            throw new AiException(BUSY);
        }
        if (questions == null) throw new AiException(BUSY);
        List<QuizQuestion> good = new ArrayList<>();
        for (QuizQuestion q : questions) if (q != null && q.isValid() && good.size() < Rules.QUIZ_SIZE) good.add(q);
        if (good.size() < Rules.QUIZ_SIZE) throw new AiException(BUSY);
        return good;
    }

    /** Some models wrap JSON in ```json ... ``` even when asked not to. */
    private static String stripFences(String s) {
        s = s.trim();
        if (s.startsWith("```")) s = s.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "");
        return s;
    }

    // ---------- the HTTP call to Gemini ----------

    /** Sends the prompt and the photos, returns the model's text answer. */
    private static String call(String prompt, List<byte[]> photos) throws AiException {
        String key, model;
        try {
            key = DBManager.setting("aiKey");
            model = DBManager.setting("aiModel");
        } catch (SQLException e) {
            throw new AiException(BUSY);
        }
        if (key == null) throw new AiException("The AI isn't set up yet: add an aiKey= line to db.properties.");
        if (model == null) model = DEFAULT_MODEL;

        JsonArray parts = new JsonArray();
        JsonObject text = new JsonObject();
        text.addProperty("text", prompt);
        parts.add(text);
        for (byte[] jpeg : photos) {
            JsonObject data = new JsonObject();
            data.addProperty("mime_type", "image/jpeg");
            data.addProperty("data", Base64.getEncoder().encodeToString(jpeg));
            JsonObject part = new JsonObject();
            part.add("inline_data", data);
            parts.add(part);
        }
        JsonObject content = new JsonObject();
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject config = new JsonObject();
        config.addProperty("responseMimeType", "application/json");
        config.addProperty("temperature", 0.2);
        JsonObject body = new JsonObject();
        body.add("contents", contents);
        body.add("generationConfig", config);

        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", key)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> res;
        try {
            res = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new AiException(BUSY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException(BUSY);
        }
        if (res.statusCode() != 200) {
            System.err.println("AI call failed: HTTP " + res.statusCode() + " " + res.body()); // for the developer
            if (res.statusCode() == 400 || res.statusCode() == 401 || res.statusCode() == 403)
                throw new AiException("The AI rejected the request. Check aiKey (and aiModel) in db.properties.");
            if (res.statusCode() == 429) // Google names the quota it hit, e.g. "GenerateRequestsPerDayPerProjectPerModel-FreeTier"
                throw new AiException(res.body().contains("PerDay")
                        ? "Today's free AI limit is used up. Try again tomorrow."
                        : "Too many AI requests at once. Wait a minute and try again.");
            throw new AiException(BUSY); // 5xx = Google is down or overloaded
        }
        try {
            return JsonParser.parseString(res.body()).getAsJsonObject()
                    .getAsJsonArray("candidates").get(0).getAsJsonObject()
                    .getAsJsonObject("content").getAsJsonArray("parts").get(0).getAsJsonObject()
                    .get("text").getAsString();
        } catch (RuntimeException e) {
            System.err.println("AI answer had no text: " + res.body()); // e.g. blocked by a safety filter
            throw new AiException(BUSY);
        }
    }
}
