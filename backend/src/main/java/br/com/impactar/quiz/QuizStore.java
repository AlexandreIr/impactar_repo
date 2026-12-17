package br.com.impactar.quiz;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.quiz.dto.QuizEditorRequest;
import br.com.impactar.quiz.dto.QuizEditorResponse;
import br.com.impactar.quiz.dto.QuizEditorResponse.Option;
import br.com.impactar.quiz.dto.QuizEditorResponse.Question;
import br.com.impactar.quiz.dto.QuizStatus;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL da avaliação do curso. Participa da transação de quem chama. */
@Repository
public class QuizStore {

    private record Row(UUID questionId, String statement, Option option) {
    }

    private record Settings(boolean active, int passingScore) {
    }

    private static final String QUESTIONS_SQL = """
            select q.id as question_id, q.statement, o.id as option_id, o.text, o.correct
              from quiz_questions q
              join quiz_options o on o.question_id = q.id
             where q.course_id = :courseId
             order by q.order_index, q.id, o.order_index, o.id
            """;

    private static final String STATUS_SQL = """
            select q.passing_score,
                   (select count(*) from quiz_questions qq where qq.course_id = q.course_id) as questions,
                   max(a.score)                     as best_score,
                   count(a.id)                      as attempts,
                   coalesce(bool_or(a.passed), false) as passed
              from quizzes q
              left join quiz_attempts a on a.course_id = q.course_id and a.user_id = :userId
             where q.course_id = :courseId and q.active
             group by q.course_id, q.passing_score
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public QuizStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    // ------------------------------------------------------------------ aluno

    /** Cursos em que o aluno ainda precisa ser aprovado na avaliação (função quiz_pending, V16). */
    public Set<UUID> pendingCourseIds(UUID userId, Collection<UUID> courseIds) {
        if (courseIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.query(
                "select c.id from courses c where c.id in (:courseIds) and quiz_pending(:userId, c.id)",
                new MapSqlParameterSource("userId", userId).addValue("courseIds", courseIds),
                (rs, row) -> rs.getObject("id", UUID.class)));
    }

    /** Vazio = curso sem avaliação ativa. */
    public Optional<QuizStatus> status(UUID userId, UUID courseId) {
        return jdbc.query(STATUS_SQL,
                new MapSqlParameterSource("userId", userId).addValue("courseId", courseId),
                (rs, row) -> new QuizStatus(
                        rs.getInt("passing_score"), rs.getInt("questions"),
                        rs.getObject("best_score", Integer.class), rs.getInt("attempts"), rs.getBoolean("passed")))
                .stream().findFirst();
    }

    public void insertAttempt(UUID userId, UUID courseId, int correct, int total, int score, int passingScore,
                              boolean passed, Instant now) {
        jdbc.update("""
                insert into quiz_attempts (user_id, course_id, correct_answers, total_questions, score,
                                           passing_score, passed, submitted_at)
                values (:userId, :courseId, :correct, :total, :score, :passingScore, :passed, :now)
                """, new MapSqlParameterSource("userId", userId)
                .addValue("courseId", courseId)
                .addValue("correct", correct)
                .addValue("total", total)
                .addValue("score", score)
                .addValue("passingScore", passingScore)
                .addValue("passed", passed)
                .addValue("now", timestamp(now)));
    }

    // ------------------------------------------------------------------ editor

    /** Com o gabarito. Vazio = nunca configurada. */
    public Optional<QuizEditorResponse> find(UUID courseId) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
        Optional<Settings> settings = jdbc.query(
                "select active, passing_score from quizzes where course_id = :courseId", params,
                (rs, row) -> new Settings(rs.getBoolean("active"), rs.getInt("passing_score")))
                .stream().findFirst();
        return settings.map(quiz -> new QuizEditorResponse(quiz.active(), quiz.passingScore(), questions(params)));
    }

    private List<Question> questions(MapSqlParameterSource params) {
        List<Row> rows = jdbc.query(QUESTIONS_SQL, params, (rs, row) -> new Row(
                rs.getObject("question_id", UUID.class), rs.getString("statement"),
                new Option(rs.getObject("option_id", UUID.class), rs.getString("text"), rs.getBoolean("correct"))));

        Map<UUID, Question> questions = new LinkedHashMap<>();
        for (Row row : rows) {
            questions.computeIfAbsent(row.questionId(),
                    id -> new Question(id, row.statement(), new ArrayList<>())).options().add(row.option());
        }
        return List.copyOf(questions.values());
    }

    /** A linha de quizzes fica travada até o fim da transação: duas edições ao mesmo tempo entram em fila. */
    public void saveSettings(UUID courseId, boolean active, int passingScore, Instant now) {
        jdbc.update("""
                insert into quizzes (course_id, active, passing_score, updated_at)
                values (:courseId, :active, :passingScore, :now)
                    on conflict (course_id) do update
                   set active = excluded.active, passing_score = excluded.passing_score,
                       updated_at = excluded.updated_at
                """, new MapSqlParameterSource("courseId", courseId)
                .addValue("active", active)
                .addValue("passingScore", passingScore)
                .addValue("now", timestamp(now)));
    }

    /** Troca todas as questões. Os ids mudam: quem estava respondendo a versão antiga recebe 409 ao enviar. */
    public void replaceQuestions(UUID courseId, List<QuizEditorRequest.Question> questions) {
        jdbc.update("delete from quiz_questions where course_id = :courseId",
                new MapSqlParameterSource("courseId", courseId));

        List<MapSqlParameterSource> questionRows = new ArrayList<>();
        List<MapSqlParameterSource> optionRows = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            UUID questionId = UUID.randomUUID();
            questionRows.add(new MapSqlParameterSource("id", questionId)
                    .addValue("courseId", courseId)
                    .addValue("statement", questions.get(i).statement())
                    .addValue("orderIndex", i));
            List<QuizEditorRequest.Option> options = questions.get(i).options();
            for (int j = 0; j < options.size(); j++) {
                optionRows.add(new MapSqlParameterSource("questionId", questionId)
                        .addValue("text", options.get(j).text())
                        .addValue("correct", options.get(j).correct())
                        .addValue("orderIndex", j));
            }
        }
        jdbc.batchUpdate("""
                insert into quiz_questions (id, course_id, statement, order_index)
                values (:id, :courseId, :statement, :orderIndex)
                """, questionRows.toArray(new MapSqlParameterSource[0]));
        jdbc.batchUpdate("""
                insert into quiz_options (question_id, text, correct, order_index)
                values (:questionId, :text, :correct, :orderIndex)
                """, optionRows.toArray(new MapSqlParameterSource[0]));
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
