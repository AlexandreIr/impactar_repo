package br.com.impactar.note;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.course.Course;
import br.com.impactar.course.Lesson;
import br.com.impactar.note.dto.NoteResponse;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL das anotações. Toda instrução filtra pelo dono (D7). */
@Repository
public class NoteStore {

    private static final String SELECT = """
            select n.id, n.course_id, n.lesson_id, n.position_seconds, n.content, n.created_at, n.updated_at,
                   coalesce(c.title, n.course_title) as course_title,
                   coalesce(m.title, n.module_title) as module_title,
                   coalesce(l.title, n.lesson_title) as lesson_title
              from lesson_notes n
              left join courses c on c.id = n.course_id
              left join lessons l on l.id = n.lesson_id
              left join modules m on m.id = l.module_id
             where n.user_id = :userId
            """;

    private static final String BY_LESSON_SQL = SELECT + """
               and n.lesson_id = :lessonId
             order by n.position_seconds nulls first, n.created_at, n.id
            """;

    /** Curso em ordem alfabética, aulas na ordem do curso e as excluídas no fim dele. */
    private static final String ALL_SQL = SELECT + """
             order by lower(coalesce(c.title, n.course_title)), n.course_id,
                      m.order_index nulls last, m.id, l.order_index, l.id, n.lesson_title,
                      n.position_seconds nulls first, n.created_at, n.id
            """;

    private static final String INSERT_SQL = """
            insert into lesson_notes (user_id, course_id, lesson_id, course_title, module_title, lesson_title,
                                      position_seconds, content, created_at, updated_at)
            values (:userId, :courseId, :lessonId, :courseTitle, :moduleTitle, :lessonTitle,
                    cast(:positionSeconds as integer), :content, :now, :now)
            returning id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public NoteStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    public List<NoteResponse> findByLesson(UUID userId, UUID lessonId) {
        return jdbc.query(BY_LESSON_SQL, params(userId).addValue("lessonId", lessonId), NoteStore::map);
    }

    public List<NoteResponse> findAll(UUID userId) {
        return jdbc.query(ALL_SQL, params(userId), NoteStore::map);
    }

    public Optional<NoteResponse> find(UUID userId, UUID noteId) {
        return jdbc.query(SELECT + " and n.id = :noteId", params(userId).addValue("noteId", noteId), NoteStore::map)
                .stream().findFirst();
    }

    public long count(UUID userId) {
        Long total = jdbc.queryForObject("select count(*) from lesson_notes where user_id = :userId",
                params(userId), Long.class);
        return total == null ? 0 : total;
    }

    /** Guarda os títulos para a anotação continuar legível se a aula ou o curso for excluído. */
    public UUID insert(UUID userId, Lesson lesson, Integer positionSeconds, String content, Instant now) {
        Course course = lesson.getModule().getCourse();
        return jdbc.queryForObject(INSERT_SQL, params(userId)
                .addValue("courseId", course.getId())
                .addValue("lessonId", lesson.getId())
                .addValue("courseTitle", course.getTitle())
                .addValue("moduleTitle", lesson.getModule().getTitle())
                .addValue("lessonTitle", lesson.getTitle())
                .addValue("positionSeconds", positionSeconds)
                .addValue("content", content)
                .addValue("now", timestamp(now)), UUID.class);
    }

    /** false = não existe ou é de outro usuário. */
    public boolean update(UUID userId, UUID noteId, String content, Instant now) {
        return jdbc.update("""
                update lesson_notes set content = :content, updated_at = :now
                 where id = :noteId and user_id = :userId
                """, params(userId).addValue("noteId", noteId)
                .addValue("content", content).addValue("now", timestamp(now))) > 0;
    }

    public boolean delete(UUID userId, UUID noteId) {
        return jdbc.update("delete from lesson_notes where id = :noteId and user_id = :userId",
                params(userId).addValue("noteId", noteId)) > 0;
    }

    private static NoteResponse map(ResultSet rs, int row) throws SQLException {
        return new NoteResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("course_id", UUID.class),
                rs.getString("course_title"),
                rs.getString("module_title"),
                rs.getObject("lesson_id", UUID.class),
                rs.getString("lesson_title"),
                rs.getObject("position_seconds", Integer.class),
                rs.getString("content"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    private static MapSqlParameterSource params(UUID userId) {
        return new MapSqlParameterSource("userId", userId);
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
