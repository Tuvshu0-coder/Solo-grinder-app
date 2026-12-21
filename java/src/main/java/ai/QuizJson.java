// QuizJson: reads the AI's answer and stores quiz questions as JSON text (Quiz.questions column).
//
// The AI's answer is never trusted as-is: every question must have text, exactly Rules.QUIZ_OPTIONS
// options and a correctIndex that points at one of them. No database or network here, so it is
// unit-tested in src/test/java/ai/QuizJsonTest.java.
package ai;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import model.AiQuizQuestion;
import util.Rules;

public final class QuizJson {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_QUESTION = 400;
    private static final int MAX_OPTION = 200;
    private static final int MAX_EXPLANATION = 600;
    private static final int MAX_REASON = 200;

    private QuizJson() {}

    /** What the AI answered: does the photo fit the topic, why not, and the questions. */
    public record AiAnswer(boolean matchesTopic, String reason, List<AiQuizQuestion> questions) {}

    /** The JSON shape the AI is asked for (also put into the prompt). */
    public static final String AI_SHAPE = """
            {"matchesTopic": true, "reason": "", "questions": [
              {"question": "...", "options": ["...", "...", "...", "..."], "correctIndex": 0, "explanation": "..."}
            ]}""";

    /** Parses and checks the AI's answer. Throws AiException if it is not usable. */
    public static AiAnswer parseAi(String text) throws AiException {
        if (text == null || text.isBlank()) throw new AiException("The AI sent an empty answer. Please try again.");
        JsonNode root;
        try {
            root = MAPPER.readTree(stripFences(text));
        } catch (JsonProcessingException e) {
            throw new AiException("The AI's answer could not be read. Please try again.");
        }
        if (root == null || !root.isObject()) throw new AiException("The AI's answer could not be read. Please try again.");

        boolean matches = root.path("matchesTopic").asBoolean(false);
        String reason = cut(root.path("reason").asText(""), MAX_REASON);
        if (!matches) return new AiAnswer(false, reason, List.of());

        List<AiQuizQuestion> questions = readQuestions(root.path("questions"));
        if (questions.size() < Rules.QUIZ_QUESTIONS)
            throw new AiException("The AI wrote too few good questions. Please try again.");
        return new AiAnswer(true, reason, questions.subList(0, Rules.QUIZ_QUESTIONS));
    }

    /** The questions (with the right answers) as JSON text for the database. */
    public static String toJson(List<AiQuizQuestion> questions) {
        ArrayNode list = MAPPER.createArrayNode();
        for (AiQuizQuestion q : questions) {
            ObjectNode o = list.addObject();
            o.put("question", q.getQuestion());
            ArrayNode opts = o.putArray("options");
            q.getOptions().forEach(opts::add);
            o.put("correctIndex", q.getCorrectIndex());
            o.put("explanation", q.getExplanation());
        }
        return list.toString();
    }

    /** Reads questions saved by toJson. */
    public static List<AiQuizQuestion> fromJson(String json) {
        try {
            return readQuestions(MAPPER.readTree(json));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Quiz.questions is not valid JSON", e);
        }
    }

    /** Keeps only the well-formed questions; a broken one is skipped, not fixed. */
    private static List<AiQuizQuestion> readQuestions(JsonNode array) {
        List<AiQuizQuestion> list = new ArrayList<>();
        if (array == null || !array.isArray()) return list;
        for (JsonNode q : array) {
            String text = q.path("question").asText("").strip();
            JsonNode opts = q.path("options");
            JsonNode idx = q.path("correctIndex");
            if (text.isEmpty() || !opts.isArray() || opts.size() != Rules.QUIZ_OPTIONS || !idx.isInt()) continue;
            int correct = idx.asInt();
            if (correct < 0 || correct >= Rules.QUIZ_OPTIONS) continue;

            List<String> options = new ArrayList<>();
            for (JsonNode o : opts) {
                String s = o.asText("").strip();
                if (!s.isEmpty()) options.add(cut(s, MAX_OPTION));
            }
            if (options.size() != Rules.QUIZ_OPTIONS) continue;
            list.add(new AiQuizQuestion(cut(text, MAX_QUESTION), options, correct,
                    cut(q.path("explanation").asText("").strip(), MAX_EXPLANATION)));
        }
        return list;
    }

    /** Some models wrap JSON in ```json ... ``` even when asked not to. */
    private static String stripFences(String text) {
        String t = text.strip();
        if (t.startsWith("```")) {
            int firstLine = t.indexOf('\n');
            int end = t.lastIndexOf("```");
            if (firstLine > 0 && end > firstLine) t = t.substring(firstLine + 1, end);
        }
        return t;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
