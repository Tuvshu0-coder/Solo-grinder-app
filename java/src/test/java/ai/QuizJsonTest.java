// Unit tests for reading the AI's answer: no network, no database.
package ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import model.AiQuizQuestion;
import util.Rules;

class QuizJsonTest {

    static String question(int correct) {
        return "{\"question\":\"2+2=?\",\"options\":[\"3\",\"4\",\"5\",\"6\"],\"correctIndex\":" + correct
                + ",\"explanation\":\"Because.\"}";
    }

    static String answer(int count) {
        StringBuilder qs = new StringBuilder();
        for (int i = 0; i < count; i++) qs.append(i == 0 ? "" : ",").append(question(i % 4));
        return "{\"matchesTopic\":true,\"reason\":\"\",\"questions\":[" + qs + "]}";
    }

    @Test
    void readsAGoodAnswer() throws AiException {
        QuizJson.AiAnswer a = QuizJson.parseAi(answer(5));
        assertTrue(a.matchesTopic());
        assertEquals(Rules.QUIZ_QUESTIONS, a.questions().size());
        assertEquals(List.of("3", "4", "5", "6"), a.questions().get(0).getOptions());
        assertEquals(2, a.questions().get(2).getCorrectIndex());
    }

    @Test
    void keepsOnlyFiveWhenTheAiWritesMore() throws AiException {
        assertEquals(5, QuizJson.parseAi(answer(7)).questions().size());
    }

    @Test
    void acceptsJsonInsideMarkdownFences() throws AiException {
        assertEquals(5, QuizJson.parseAi("```json\n" + answer(5) + "\n```").questions().size());
    }

    @Test
    void photoThatDoesNotMatchTheTopic() throws AiException {
        QuizJson.AiAnswer a = QuizJson.parseAi("{\"matchesTopic\":false,\"reason\":\"This is a cat.\",\"questions\":[]}");
        assertFalse(a.matchesTopic());
        assertEquals("This is a cat.", a.reason());
    }

    @Test
    void skipsBrokenQuestionsAndFailsIfTooFewAreLeft() {
        String bad = "{\"question\":\"x\",\"options\":[\"a\",\"b\"],\"correctIndex\":0}"; // only 2 options
        String outOfRange = question(7);                                                    // no option 7
        String json = "{\"matchesTopic\":true,\"questions\":[" + question(0) + "," + bad + "," + outOfRange
                + "," + question(1) + "," + question(2) + "," + question(3) + "]}";
        assertThrows(AiException.class, () -> QuizJson.parseAi(json)); // only 4 good ones
    }

    @Test
    void notJsonAtAll() {
        assertThrows(AiException.class, () -> QuizJson.parseAi("Sorry, I can't help with that."));
        assertThrows(AiException.class, () -> QuizJson.parseAi(""));
        assertThrows(AiException.class, () -> QuizJson.parseAi(null));
    }

    @Test
    void savedQuestionsComeBackTheSame() throws AiException {
        List<AiQuizQuestion> qs = QuizJson.parseAi(answer(5)).questions();
        List<AiQuizQuestion> back = QuizJson.fromJson(QuizJson.toJson(qs));
        assertEquals(qs.size(), back.size());
        for (int i = 0; i < qs.size(); i++) {
            assertEquals(qs.get(i).getQuestion(), back.get(i).getQuestion());
            assertEquals(qs.get(i).getOptions(), back.get(i).getOptions());
            assertEquals(qs.get(i).getCorrectIndex(), back.get(i).getCorrectIndex());
            assertEquals(qs.get(i).getExplanation(), back.get(i).getExplanation());
        }
    }

    @Test
    void imageTypeComesFromTheBytes() {
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0, 0, 0, 0, 0};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};
        byte[] heic = "\0\0\0\u0018ftypheic....".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("image/jpeg", ImageType.detect(jpg));
        assertEquals("image/png", ImageType.detect(png));
        assertEquals("image/heic", ImageType.detect(heic));
        assertNull(ImageType.detect("<html>not a pic</html>".getBytes(StandardCharsets.US_ASCII)));
        assertNull(ImageType.detect(new byte[3]));
    }
}
