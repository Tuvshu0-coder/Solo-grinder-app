// QuizGenerator: anything that can turn a homework photo into quiz questions (an INTERFACE).
//
// QuizServlet only knows this interface, not Gemini. To use another AI later, write one more class
// that implements it (e.g. ClaudeQuizGenerator) and change the one line that creates it (POLYMORPHISM).
package ai;

import java.util.List;

import model.AiQuizQuestion;

public interface QuizGenerator {

    /**
     * Writes Rules.QUIZ_QUESTIONS questions about `topic` from the homework photo.
     *
     * @param image    the photo's bytes
     * @param mimeType "image/jpeg", "image/png", "image/webp", "image/heic" or "image/heif"
     * @throws AiException with a message for the student if no quiz could be made
     */
    List<AiQuizQuestion> generate(String subject, String topic, byte[] image, String mimeType) throws AiException;
}
