package br.com.impactar.prerequisite;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.learning.LessonProgress;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.prerequisite.dto.PrerequisiteResponse;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL dos pré-requisitos. Participa da transação de quem chama. */
@Repository
public class PrerequisiteStore {

    /** courseId exige requiredId. */
    public record Edge(UUID courseId, UUID requiredId) {
    }

    /** Pré-requisito que falta ao aluno para um curso. */
    private record Missing(UUID courseId, CourseRef required) {
    }

    /** Chave do advisory lock das alterações (qualquer número fixo e exclusivo). */
    private static final long EDIT_LOCK_KEY = 0x5052_4552_4551L;   // "PREREQ"

    /**
     * Pré-requisitos publicados que o aluno ainda não concluiu, para vários cursos de uma vez.
     * Concluído = certificado do curso, ou nenhuma aula pendente e avaliação aprovada (quiz_pending, V16). Curso exigido sem aulas não trava ninguém.
     * Quem já concluiu o próprio curso não é bloqueado por pré-requisito adicionado depois.
     */
    private static final String MISSING_SQL = """
            with certified as (
                select course_id from certificates where user_id = :userId and course_id is not null
            ),
            lesson_status as (
                select m.course_id, (lp.completed_at is not null) as done
                  from modules m
                  join lessons l on l.module_id = m.id
                  left join lesson_progress lp on lp.lesson_id = l.id and lp.user_id = :userId
                 where m.course_id in (:courseIds)
                    or m.course_id in (select required_course_id from course_prerequisites
                                        where course_id in (:courseIds))
            ),
            pending as (
                select course_id from lesson_status group by course_id
                having not bool_and(done) or quiz_pending(:userId, course_id)
            ),
            finished as (
                select course_id from lesson_status group by course_id
                having bool_and(done) and not quiz_pending(:userId, course_id)
                 union
                select course_id from certified
            )
            select cp.course_id, r.id as required_id, r.title
              from course_prerequisites cp
              join courses r on r.id = cp.required_course_id and r.is_published
             where cp.course_id in (:courseIds)
               and r.id in (select course_id from pending)
               and r.id not in (select course_id from certified)
               and cp.course_id not in (select course_id from finished)
             order by r.title, r.id
            """;

    private static final String LIST_SQL = """
            select r.id, r.title, r.is_published
              from course_prerequisites cp
              join courses r on r.id = cp.required_course_id
             where cp.course_id = :courseId
             order by r.title, r.id
            """;

    /**
     * Aula nova em curso já concluído (D14): entra como concluída para quem tinha 100% das outras aulas
     * (e a avaliação aprovada, se houver) ou o certificado. updated_at = nunca vista, para não virar a "última aula" do aluno na retomada.
     */
    private static final String COMPLETE_NEW_LESSON_SQL = """
            insert into lesson_progress (user_id, lesson_id, completed_at, updated_at)
            select concluded.user_id, :lessonId, :now, :neverSeen
              from (
                    select lp.user_id
                      from lesson_progress lp
                      join lessons l on l.id = lp.lesson_id
                      join modules m on m.id = l.module_id
                     where m.course_id = :courseId
                       and l.id <> :lessonId
                       and lp.completed_at is not null
                     group by lp.user_id
                    having count(*) = (select count(*)
                                         from lessons l2
                                         join modules m2 on m2.id = l2.module_id
                                        where m2.course_id = :courseId and l2.id <> :lessonId)
                       and not quiz_pending(lp.user_id, :courseId)
                     union
                    select c.user_id
                      from certificates c
                     where c.course_id = :courseId
                   ) concluded
                on conflict (user_id, lesson_id) do nothing
            returning user_id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public PrerequisiteStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    /** Curso -> pré-requisitos que faltam. Cursos liberados não aparecem. courseIds não pode ser vazio. */
    public Map<UUID, List<CourseRef>> missing(UUID userId, Collection<UUID> courseIds) {
        List<Missing> rows = jdbc.query(MISSING_SQL,
                new MapSqlParameterSource("userId", userId).addValue("courseIds", courseIds),
                (rs, row) -> new Missing(
                        rs.getObject("course_id", UUID.class),
                        new CourseRef(rs.getObject("required_id", UUID.class), rs.getString("title"))));

        Map<UUID, List<CourseRef>> result = new LinkedHashMap<>();
        for (Missing item : rows) {
            result.computeIfAbsent(item.courseId(), key -> new ArrayList<>()).add(item.required());
        }
        return result;
    }

    public List<PrerequisiteResponse> list(UUID courseId) {
        return jdbc.query(LIST_SQL, new MapSqlParameterSource("courseId", courseId),
                (rs, row) -> new PrerequisiteResponse(
                        rs.getObject("id", UUID.class), rs.getString("title"), rs.getBoolean("is_published")));
    }

    /** Todas as ligações (dezenas, no máximo centenas de linhas): base da busca de ciclos. */
    public List<Edge> edges() {
        return jdbc.query("select course_id, required_course_id from course_prerequisites", new MapSqlParameterSource(),
                (rs, row) -> new Edge(
                        rs.getObject("course_id", UUID.class), rs.getObject("required_course_id", UUID.class)));
    }

    /** Alterações rodam em fila até o fim da transação: duas ao mesmo tempo poderiam formar um ciclo. */
    public void lockEdits() {
        jdbc.queryForObject("select count(*) from (select pg_advisory_xact_lock(:key)) edit_lock",
                new MapSqlParameterSource("key", EDIT_LOCK_KEY), Long.class);
    }

    public void replace(UUID courseId, Collection<UUID> requiredIds) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId)
                .addValue("requiredIds", requiredIds);
        jdbc.update("delete from course_prerequisites where course_id = :courseId", params);
        if (!requiredIds.isEmpty()) {
            jdbc.update("""
                    insert into course_prerequisites (course_id, required_course_id)
                    select :courseId, c.id from courses c where c.id in (:requiredIds)
                    """, params);
        }
    }

    /** Retorna os alunos que receberam a aula como concluída. A aula precisa já estar no banco (flush). */
    public List<UUID> completeNewLesson(UUID courseId, UUID lessonId, Instant now) {
        return jdbc.query(COMPLETE_NEW_LESSON_SQL,
                new MapSqlParameterSource("courseId", courseId)
                        .addValue("lessonId", lessonId)
                        .addValue("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                        .addValue("neverSeen", OffsetDateTime.ofInstant(LessonProgress.NEVER_SEEN, ZoneOffset.UTC)),
                (rs, row) -> rs.getObject("user_id", UUID.class));
    }
}
