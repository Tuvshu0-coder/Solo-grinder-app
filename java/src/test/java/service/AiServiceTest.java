// Reading the AI's JSON answers: no network, no database.
package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import model.QuizQuestion;
import service.AiService.AiException;

class AiServiceTest {

    private static final String Q = "{\"question\":\"2+2?\",\"options\":[\"3\",\"4\",\"5\",\"6\"],\"answer\":1}";

    @Test
    void readsVerdict() throws Exception {
        assertTrue(AiService.parseVerdict("{\"done\": true, \"reason\": \"Бүх дасгал хийгдсэн.\"}").done());
        AiService.Verdict v = AiService.parseVerdict("```json\n{\"done\": false, \"reason\": \"\"}\n```");
        assertFalse(v.done());
        assertEquals("No reason given.", v.reason());
    }

    @Test
    void badVerdictIsBusy() {
        assertThrows(AiException.class, () -> AiService.parseVerdict("Sure! The homework is done."));
        assertThrows(AiException.class, () -> AiService.parseVerdict("{\"reason\": \"x\"}"));
    }

    @Test
    void quizKeepsFiveValidQuestions() throws Exception {
        String bad = "{\"question\":\"x\",\"options\":[\"a\",\"b\"],\"answer\":0}";
        String json = "[" + String.join(",", Q, bad, Q, Q, Q, Q, Q) + "]";
        List<QuizQuestion> quiz = AiService.parseQuiz(json);
        assertEquals(5, quiz.size());
        assertEquals(1, quiz.get(0).getAnswer());
        assertEquals(quiz.size(), QuizQuestion.listFromJson(QuizQuestion.toJson(quiz)).size()); // stored and read back
    }

    @Test
    void tooFewOrBrokenQuizIsBusy() {
        assertThrows(AiException.class, () -> AiService.parseQuiz("[" + Q + "]"));
        assertThrows(AiException.class, () -> AiService.parseQuiz("{\"questions\": []}"));
        assertThrows(AiException.class, () -> AiService.parseQuiz("[" + Q.replace("\"answer\":1", "\"answer\":7") + "," + Q + "," + Q + "," + Q + "," + Q + "]"));
    }
}
