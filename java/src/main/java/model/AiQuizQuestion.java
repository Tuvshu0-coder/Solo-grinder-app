// One multiple-choice question of an AI quiz. correctIndex says which of the options is right.
// The page only gets the question and the options until the quiz is sent in (see QuizServlet).
package model;

import java.util.List;

public class AiQuizQuestion {
    private final String question;
    private final List<String> options;
    private final int correctIndex;
    private final String explanation;

    public AiQuizQuestion(String question, List<String> options, int correctIndex, String explanation) {
        this.question = question;
        this.options = List.copyOf(options);
        this.correctIndex = correctIndex;
        this.explanation = explanation;
    }

    public String getQuestion() { return question; }
    public List<String> getOptions() { return options; }
    public int getCorrectIndex() { return correctIndex; }
    public String getExplanation() { return explanation; }
}
