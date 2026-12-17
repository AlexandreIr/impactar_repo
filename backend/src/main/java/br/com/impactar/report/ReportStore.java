package br.com.impactar.report;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import javax.sql.DataSource;

import br.com.impactar.learning.ProgressInfo;
import br.com.impactar.report.dto.DashboardResponse.CertificateStats;
import br.com.impactar.report.dto.DashboardResponse.TrailStats;
import br.com.impactar.report.dto.DashboardResponse.UserStats;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Agregações do painel e linhas da exportação, sem carregar entidades.
 * Os dois usam as mesmas CTEs: para o mesmo filtro, os números batem.
 */
@Repository
public class ReportStore {

    /** Alunos ativos dentro do filtro. Com trilha escolhida, só os matriculados nela. */
    private static final String STUDENTS_CTE = """
            with students as (
                select u.id, u.name, u.email, u.functional_id, u.last_login_at,
                       s.name as school_name, d.name as directorate_name
                  from users u
                  left join schools s on s.id = u.school_id
                  left join regional_directorates d on d.id = s.directorate_id
                 where u.role = 'STUDENT'
                   and u.active
                   and (cast(:directorateId as uuid) is null or s.directorate_id = cast(:directorateId as uuid))
                   and (cast(:schoolId as uuid) is null or s.id = cast(:schoolId as uuid))
                   and (cast(:trailId as uuid) is null
                        or exists (select 1 from trail_enrollments te
                                    where te.user_id = u.id and te.trail_id = cast(:trailId as uuid)))
            )
            """;

    /**
     * Uma linha por aluno e trilha publicada. Concluída = certificado da trilha, ou 100% das aulas
     * dos cursos publicados e nenhuma avaliação pendente (mesma regra do TrailAssignmentStore). Iniciada = abriu alguma aula.
     */
    private static final String PROGRESS_CTE = STUDENTS_CTE + """
            , filtered_trails as (
                select id, title
                  from trails
                 where is_published
                   and (cast(:trailId as uuid) is null or id = cast(:trailId as uuid))
            ),
            trail_lessons as (
                select tc.trail_id, l.id as lesson_id
                  from trail_courses tc
                  join filtered_trails t on t.id = tc.trail_id
                  join courses c on c.id = tc.course_id and c.is_published
                  join modules m on m.course_id = c.id
                  join lessons l on l.module_id = m.id
            ),
            totals as (
                select trail_id, count(*) as lessons from trail_lessons group by trail_id
            ),
            done as (
                select tl.trail_id, lp.user_id,
                       count(lp.completed_at)  as lessons,
                       max(lp.completed_at)    as last_completed_at
                  from trail_lessons tl
                  join lesson_progress lp on lp.lesson_id = tl.lesson_id
                 group by tl.trail_id, lp.user_id
            ),
            enrolled as (
                select te.user_id, te.trail_id, te.mandatory, te.due_date, te.assigned_at,
                       coalesce(totals.lessons, 0) as total_lessons,
                       coalesce(done.lessons, 0)   as completed_lessons,
                       done.user_id is not null    as started,
                       done.last_completed_at,
                       cert.issued_at              as certified_at,
                       cert.issued_at is not null
                           or (totals.lessons > 0 and done.lessons >= totals.lessons
                               and not exists (select 1
                                                 from trail_courses tc
                                                 join courses c on c.id = tc.course_id and c.is_published
                                                where tc.trail_id = te.trail_id
                                                  and quiz_pending(te.user_id, c.id))) as concluded
                  from trail_enrollments te
                  join students on students.id = te.user_id
                  join filtered_trails t on t.id = te.trail_id
                  left join totals on totals.trail_id = te.trail_id
                  left join done on done.trail_id = te.trail_id and done.user_id = te.user_id
                  left join certificates cert on cert.trail_id = te.trail_id and cert.user_id = te.user_id
            ),
            situated as (
                select enrolled.*,
                       case when concluded then 'CONCLUIDA'
                            when due_date < :today then 'ATRASADA'
                            when started then 'EM_ANDAMENTO'
                            else 'NAO_INICIADA'
                       end as situation,
                       case when concluded then coalesce(certified_at, last_completed_at) end as concluded_at
                  from enrolled
            )
            """;

    private static final String USERS_SQL = STUDENTS_CTE + """
            select count(*)                                            as total,
                   count(*) filter (where last_login_at >= :loginSince) as logged_in,
                   count(*) filter (where last_login_at is null)        as never_logged_in,
                   (select count(distinct o.ref_id)
                      from email_outbox o
                      join students on students.id = o.ref_id
                     where o.kind = 'CREDENTIALS_WELCOME'
                       and o.status in ('PENDING', 'SENDING'))          as welcome_queued
              from students
            """;

    private static final String TRAILS_SQL = PROGRESS_CTE + """
            select t.id, t.title,
                   count(s.user_id)                                        as enrolled,
                   count(s.assigned_at)                                    as assigned,
                   count(*) filter (where s.situation = 'NAO_INICIADA')    as not_started,
                   count(*) filter (where s.situation = 'EM_ANDAMENTO')    as in_progress,
                   count(*) filter (where s.situation = 'ATRASADA')        as late,
                   count(*) filter (where s.situation = 'CONCLUIDA')       as completed
              from filtered_trails t
              left join situated s on s.trail_id = t.id
             group by t.id, t.title
             order by t.title, t.id
            """;

    private static final String CERTIFICATES_SQL = STUDENTS_CTE + """
            select count(c.course_id) as courses, count(c.trail_id) as trails
              from certificates c
              join students on students.id = c.user_id
             where (cast(:since as timestamptz) is null or c.issued_at >= cast(:since as timestamptz))
               and (cast(:trailId as uuid) is null
                    or c.trail_id = cast(:trailId as uuid)
                    or c.course_id in (select course_id from trail_courses where trail_id = cast(:trailId as uuid)))
            """;

    private static final String PROGRESS_SQL = PROGRESS_CTE + """
            select st.name, st.email, st.functional_id, st.directorate_name, st.school_name, st.last_login_at,
                   t.title, s.mandatory, s.due_date, s.completed_lessons, s.total_lessons, s.situation, s.concluded_at
              from situated s
              join students st on st.id = s.user_id
              join filtered_trails t on t.id = s.trail_id
             order by st.name, st.id, t.title, t.id
            """;

    /** Lote lido do banco por vez na exportação (cursor: exige transação aberta). */
    private static final int FETCH_SIZE = 500;

    private final NamedParameterJdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate cursorJdbc;

    public ReportStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
        JdbcTemplate cursor = new JdbcTemplate(dataSource);
        cursor.setFetchSize(FETCH_SIZE);
        this.cursorJdbc = new NamedParameterJdbcTemplate(cursor);
    }

    public UserStats users(ReportFilter filter, Instant loginSince) {
        return jdbc.queryForObject(USERS_SQL, params(filter).addValue("loginSince", utc(loginSince)),
                (rs, row) -> new UserStats(rs.getLong("total"), rs.getLong("logged_in"),
                        rs.getLong("never_logged_in"), rs.getLong("welcome_queued")));
    }

    public List<TrailStats> trails(ReportFilter filter, LocalDate today) {
        return jdbc.query(TRAILS_SQL, params(filter).addValue("today", today),
                (rs, row) -> new TrailStats(rs.getObject("id", UUID.class), rs.getString("title"),
                        rs.getLong("enrolled"), rs.getLong("assigned"), rs.getLong("not_started"),
                        rs.getLong("in_progress"), rs.getLong("late"), rs.getLong("completed")));
    }

    /** @param since null = desde o início */
    public CertificateStats certificates(ReportFilter filter, Instant since) {
        return jdbc.queryForObject(CERTIFICATES_SQL,
                params(filter).addValue("since", since == null ? null : utc(since)),
                (rs, row) -> new CertificateStats(rs.getLong("courses"), rs.getLong("trails")));
    }

    /** Entrega uma linha por vez, sem montar a lista na memória. Chamar dentro de uma transação. */
    public void forEachProgress(ReportFilter filter, LocalDate today, Consumer<ProgressRow> consumer) {
        cursorJdbc.query(PROGRESS_SQL, params(filter).addValue("today", today), (ResultSet rs) -> {
            consumer.accept(toRow(rs));
        });
    }

    private static ProgressRow toRow(ResultSet rs) throws SQLException {
        return new ProgressRow(
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("functional_id"),
                rs.getString("directorate_name"),
                rs.getString("school_name"),
                rs.getString("title"),
                rs.getBoolean("mandatory"),
                rs.getObject("due_date", LocalDate.class),
                ProgressInfo.of(rs.getLong("completed_lessons"), rs.getLong("total_lessons")).percent(),
                ProgressSituation.valueOf(rs.getString("situation")),
                instant(rs, "concluded_at"),
                instant(rs, "last_login_at"));
    }

    private static MapSqlParameterSource params(ReportFilter filter) {
        return new MapSqlParameterSource("directorateId", filter.directorateId())
                .addValue("schoolId", filter.schoolId())
                .addValue("trailId", filter.trailId());
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
