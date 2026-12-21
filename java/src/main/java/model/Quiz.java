// Quiz = one AI quiz, written by Gemini from a photo of the student's homework.
// OPEN until the student sends in the answers, then DONE with a score and the XP it earned.
package model;

import java.time.Instant;
import java.util.List;

public class Quiz {
    private final int id;
    private final int subjectId;
    private final String subjectName;
    private final String topic;
    private final List<AiQuizQuestion> questions;
    private final List<Integer> answers; // what the student picked per question; null while OPEN
    private final boolean done;
    private final Integer score;
    private final int xpEarned;
    private final Instant createdAt;

    public Quiz(int id, int subjectId, String subjectName, String topic, List<AiQuizQuestion> questions,
                List<Integer> answers, boolean done, Integer score, int xpEarned, Instant createdAt) {
        this.id = id;
        this.subjectId = subjectId;
        this.subjectName = subjectName;
        this.topic = topic;
        this.questions = List.copyOf(questions);
        this.answers = answers == null ? null : List.copyOf(answers);
        this.done = done;
        this.score = score;
        this.xpEarned = xpEarned;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getSubjectId() { return subjectId; }
    public String getSubjectName() { return subjectName; }
    public String getTopic() { return topic; }
    public List<AiQuizQuestion> getQuestions() { return questions; }
    public List<Integer> getAnswers() { return answers; }
    public boolean isDone() { return done; }
    public Integer getScore() { return score; }
    public int getXpEarned() { return xpEarned; }
    public Instant getCreatedAt() { return createdAt; }
    public int getTotal() { return questions.size(); }
}
