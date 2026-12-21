// The AI could not make a quiz (no API key, free limit reached, photo does not match the topic ...).
// The message is shown to the student as-is, so it must be plain, friendly English.
package ai;

public class AiException extends Exception {
    public AiException(String message) {
        super(message);
    }
}
