package br.com.impactar.trail.assignment;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.learning.ProgressInfo;
import br.com.impactar.shared.Text;
import br.com.impactar.trail.assignment.dto.AssignmentResponse;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL da atribuição. JDBC em vez de JPA porque uma atribuição grava até 2.000 alunos vezes
 * a quantidade de cursos da trilha: aqui são duas instruções, não milhares de inserts.
 * Participa da transação aberta pelo TrailAssignmentService.
 */
@Repository
public class TrailAssignmentStore {

    /** Usuário do público escolhido. eligible = aluno ativo (D4). */
    public record AudienceMember(UUID id, boolean eligible) {
    }

    private static final Map<AssignmentTarget, String> AUDIENCE_SQL = Map.of(
            AssignmentTarget.DIRECTORATE, """
                    select u.id, (u.active and u.role = 'STUDENT') as eligible
                      from users u
                      join schools s on s.id = u.school_id
                     where s.directorate_id in (:ids)
                    """,
            AssignmentTarget.SCHOOL, """
                    select u.id, (u.active and u.role = 'STUDENT') as eligible
                      from users u
                     where u.school_id in (:ids)
                    """,
            AssignmentTarget.USERS, """
                    select u.id, (u.active and u.role = 'STUDENT') as eligible
                      from users u
                     where u.id in (:ids)
                    """);

    private static final String EXISTING_SQL = """
            select user_id, mandatory
              from trail_enrollments
             where trail_id = :trailId
               and user_id in (:userIds)
            """;

    private static final String ASSIGN_MANDATORY_SQL = """
            insert into trail_enrollments (user_id, trail_id, mandatory, due_date, assigned_by, assigned_at)
            select u.id, :trailId, true, cast(:dueDate as date), :assignedBy, :assignedAt
              from users u
             where u.id in (:userIds)
                on conflict (user_id, trail_id) do update
               set mandatory   = true,
                   due_date    = excluded.due_date,
                   assigned_by = excluded.assigned_by,
                   assigned_at = excluded.assigned_at
             where not trail_enrollments.mandatory
            """;

    private static final String ASSIGN_OPTIONAL_SQL = """
            insert into trail_enrollments (user_id, trail_id, assigned_by, assigned_at)
            select u.id, :trailId, :assignedBy, :assignedAt
              from users u
             where u.id in (:userIds)
                on conflict (user_id, trail_id) do nothing
            """;

    private static final String ENROLL_COURSES_SQL = """
            insert into enrollments (user_id, course_id)
            select u.id, tc.course_id
              from trail_courses tc
              join courses c on c.id = tc.course_id and c.is_published
             cross join users u
             where tc.trail_id = :trailId
               and u.id in (:userIds)
                on conflict (user_id, course_id) do nothing
            """;

    /** Alunos matriculados na trilha, sem certificado dela, que já concluíram todos os cursos publicados. */
    private static final String CONCLUDED_SQL = """
            select u.id
              from users u
             where u.id in (:userIds)
               and not exists (select 1 from certificates c where c.user_id = u.id and c.trail_id = :trailId)
               and not exists (
                    select 1
                      from trail_courses tc
                      join courses c on c.id = tc.course_id and c.is_published
                     where tc.trail_id = :trailId
                       and not exists (select 1 from certificates cc
                                        where cc.user_id = u.id and cc.course_id = c.id)
                       and (quiz_pending(u.id, c.id)
                            or (select count(*) = 0 or count(*) > count(lp.completed_at)
                                  from modules m
                                  join lessons l on l.module_id = m.id
                                  left join lesson_progress lp on lp.lesson_id = l.id and lp.user_id = u.id
                                 where m.course_id = c.id))
                   )
            """;

    private static final String UNASSIGN_SQL = """
            update trail_enrollments
               set mandatory = false, due_date = null, assigned_by = null, assigned_at = null
             where trail_id = :trailId
               and user_id = :userId
               and assigned_at is not null
            """;

    /** Concluída = certificado da trilha, ou 100% das aulas dos cursos publicados e nenhuma avaliação pendente. */
    private static final String ASSIGNED_CTE = """
            with trail_lessons as (
                select l.id
                  from trail_courses tc
                  join courses c on c.id = tc.course_id and c.is_published
                  join modules m on m.course_id = c.id
                  join lessons l on l.module_id = m.id
                 where tc.trail_id = :trailId
            ),
            completed as (
                select lp.user_id, count(*) as lessons
                  from lesson_progress lp
                  join trail_lessons tl on tl.id = lp.lesson_id
                 where lp.completed_at is not null
                 group by lp.user_id
            ),
            assigned as (
                select u.id as user_id, u.name, u.email,
                       s.name as school_name, d.name as directorate_name,
                       te.mandatory, te.due_date, te.assigned_at,
                       coalesce(completed.lessons, 0) as completed_lessons,
                       total.lessons as total_lessons,
                       exists (select 1 from certificates c
                                where c.user_id = u.id and c.trail_id = :trailId) as certified
                  from trail_enrollments te
                  join users u on u.id = te.user_id
                  left join schools s on s.id = u.school_id
                  left join regional_directorates d on d.id = s.directorate_id
                  left join completed on completed.user_id = u.id
                 cross join (select count(*) as lessons from trail_lessons) total
                 where te.trail_id = :trailId
                   and te.assigned_at is not null
                   and (lower(u.name) like :search or u.email like :search)
            ),
            situated as (
                select assigned.*,
                       case when certified
                                 or (total_lessons > 0 and completed_lessons >= total_lessons
                                     and not exists (select 1
                                                       from trail_courses tc
                                                       join courses c on c.id = tc.course_id and c.is_published
                                                      where tc.trail_id = :trailId
                                                        and quiz_pending(assigned.user_id, c.id)))
                                 then 'CONCLUIDA'
                            when due_date < :today then 'ATRASADA'
                            else 'EM_DIA'
                       end as status
                  from assigned
            )
            """;

    private static final String STATUS_FILTER = " where status = :status";

    private final NamedParameterJdbcTemplate jdbc;

    public TrailAssignmentStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    /** Todos os usuários do público, inclusive os que não podem receber a trilha (para a prévia). */
    public List<AudienceMember> audience(AssignmentTarget target, Collection<UUID> ids) {
        return jdbc.query(AUDIENCE_SQL.get(target), new MapSqlParameterSource("ids", ids),
                (rs, row) -> new AudienceMember(rs.getObject("id", UUID.class), rs.getBoolean("eligible")));
    }

    /** Matrículas atuais na trilha: usuário -> obrigatória. userIds não pode ser vazio. */
    public Map<UUID, Boolean> existing(UUID trailId, Collection<UUID> userIds) {
        Map<UUID, Boolean> result = new HashMap<>();
        jdbc.query(EXISTING_SQL,
                new MapSqlParameterSource("trailId", trailId).addValue("userIds", userIds),
                (ResultSet rs) -> {
                    result.put(rs.getObject("user_id", UUID.class), rs.getBoolean("mandatory"));
                });
        return result;
    }

    /** Matricula na trilha e nos cursos publicados dela. userIds não pode ser vazio. */
    public void assign(UUID trailId, Collection<UUID> userIds, boolean mandatory, LocalDate dueDate,
                       UUID assignedBy, Instant assignedAt) {
        MapSqlParameterSource params = new MapSqlParameterSource("trailId", trailId)
                .addValue("userIds", userIds)
                .addValue("dueDate", dueDate)
                .addValue("assignedBy", assignedBy)
                .addValue("assignedAt", OffsetDateTime.ofInstant(assignedAt, ZoneOffset.UTC));
        jdbc.update(mandatory ? ASSIGN_MANDATORY_SQL : ASSIGN_OPTIONAL_SQL, params);
        jdbc.update(ENROLL_COURSES_SQL, params);
    }

    /** Quem, entre os informados, já concluiu a trilha por fora e ainda não tem o certificado dela. */
    public List<UUID> concludedWithoutCertificate(UUID trailId, Collection<UUID> userIds) {
        return jdbc.query(CONCLUDED_SQL,
                new MapSqlParameterSource("trailId", trailId).addValue("userIds", userIds),
                (rs, row) -> rs.getObject("id", UUID.class));
    }

    /** false = o aluno não tem esta trilha atribuída. */
    public boolean unassign(UUID trailId, UUID userId) {
        return jdbc.update(UNASSIGN_SQL,
                new MapSqlParameterSource("trailId", trailId).addValue("userId", userId)) > 0;
    }

    /** @param status null = todas as situações */
    public long count(UUID trailId, String search, AssignmentStatus status, LocalDate today) {
        Long total = jdbc.queryForObject(
                ASSIGNED_CTE + "select count(*) from situated" + (status == null ? "" : STATUS_FILTER),
                listParams(trailId, search, status, today), Long.class);
        return total == null ? 0 : total;
    }

    /** @param status null = todas as situações */
    public List<AssignmentResponse> list(UUID trailId, String search, AssignmentStatus status, LocalDate today,
                                         int limit, long offset) {
        return jdbc.query(
                ASSIGNED_CTE + "select * from situated" + (status == null ? "" : STATUS_FILTER)
                        + " order by name, user_id limit :limit offset :offset",
                listParams(trailId, search, status, today).addValue("limit", limit).addValue("offset", offset),
                (rs, row) -> toResponse(rs));
    }

    private static MapSqlParameterSource listParams(UUID trailId, String search, AssignmentStatus status,
                                                    LocalDate today) {
        return new MapSqlParameterSource("trailId", trailId)
                .addValue("search", "%" + Text.escapeLike(search) + "%")
                .addValue("status", status == null ? null : status.name())
                .addValue("today", today);
    }

    private static AssignmentResponse toResponse(ResultSet rs) throws SQLException {
        return new AssignmentResponse(
                rs.getObject("user_id", UUID.class),
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("school_name"),
                rs.getString("directorate_name"),
                rs.getBoolean("mandatory"),
                rs.getObject("due_date", LocalDate.class),
                rs.getObject("assigned_at", OffsetDateTime.class).toInstant(),
                ProgressInfo.of(rs.getLong("completed_lessons"), rs.getLong("total_lessons")).percent(),
                AssignmentStatus.valueOf(rs.getString("status")));
    }
}
