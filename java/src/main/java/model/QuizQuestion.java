// One multiple-choice question of a homework quiz. The AI writes them as JSON in exactly this shape:
// {"question": "...", "options": ["...", "...", "...", "..."], "answer": 0}   (answer = index of the right option)
package model;

import java.lang.reflect.Type;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

public class QuizQuestion {

    private static final Gson GSON = new Gson();
    private static final Type LIST = new TypeToken<List<QuizQuestion>>() {}.getType();

    private String question;
    private List<String> options;
    private int answer;

    public String getQuestion() { return question; }
    public List<String> getOptions() { return options; }
    public int getAnswer() { return answer; }

    /** A usable question: text, exactly 4 non-blank options and an answer between 0 and 3. */
    public boolean isValid() {
        return question != null && !question.isBlank() && options != null && options.size() == 4
                && options.stream().allMatch(o -> o != null && !o.isBlank()) && answer >= 0 && answer < 4;
    }

    public static String toJson(List<QuizQuestion> questions) {
        return GSON.toJson(questions, LIST);
    }

    public static List<QuizQuestion> listFromJson(String json) {
        return GSON.fromJson(json, LIST);
    }
}
