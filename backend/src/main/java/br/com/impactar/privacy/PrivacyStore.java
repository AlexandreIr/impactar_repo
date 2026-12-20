package br.com.impactar.privacy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.privacy.dto.DeletionRequestResponse;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL da LGPD (S5-02): pedidos de exclusão, exportação e anonimização.
 * As instruções de anonimização só rodam a partir de PrivacyService.complete (pedido do titular, efetivado pelo admin).
 */
@Repository
public class PrivacyStore {

    /** Exportação: cada consulta vira uma seção do arquivo. Todas filtram pelo titular. */
    static final Map<String, String> EXPORT_SQL = Map.of(
            "matriculasEmCursos", """
                    select c.title as curso, e.enrolled_at as matriculado_em
                      from enrollments e join courses c on c.id = e.course_id
                     where e.user_id = :userId order by e.enrolled_at
                    """,
            "matriculasEmTrilhas", """
                    select t.title as trilha, te.enrolled_at as matriculado_em, te.mandatory as obrigatoria,
                           te.due_date as prazo
                      from trail_enrollments te join trails t on t.id = te.trail_id
                     where te.user_id = :userId order by te.enrolled_at
                    """,
            "progressoNasAulas", """
                    select c.title as curso, l.title as aula, lp.completed_at as concluida_em,
                           lp.last_position_seconds as parou_em_segundos, lp.updated_at as ultima_atividade
                      from lesson_progress lp
                      join lessons l on l.id = lp.lesson_id
                      join modules m on m.id = l.module_id
                      join courses c on c.id = m.course_id
                     where lp.user_id = :userId order by lp.updated_at
                    """,
            "anotacoes", """
                    select course_title as curso, lesson_title as aula, position_seconds as momento_em_segundos,
                           content as texto, created_at as criada_em, updated_at as alterada_em
                      from lesson_notes where user_id = :userId order by created_at
                    """,
            "tentativasDeAvaliacao", """
                    select c.title as curso, a.score as nota, a.passing_score as nota_minima, a.passed as aprovado,
                           a.submitted_at as enviada_em
                      from quiz_attempts a join courses c on c.id = a.course_id
                     where a.user_id = :userId order by a.submitted_at
                    """,
            "certificados", """
                    select title as titulo, holder_name as nome_impresso, workload_hours as carga_horaria,
                           verification_code as codigo_de_validacao, issued_at as emitido_em
                      from certificates where user_id = :userId order by issued_at
                    """,
            "aceitesDoTermo", """
                    select terms_version as versao, accepted_at as aceito_em
                      from user_consents where user_id = :userId order by accepted_at
                    """,
            "avisos", """
                    select title as titulo, body as texto, created_at as criado_em, read_at as lido_em
                      from notifications where user_id = :userId order by created_at
                    """);

    static final String PROFILE_SQL = """
            select u.name as nome, u.email, u.functional_id as id_funcional, u.role as perfil,
                   s.name as escola, d.name as diretoria, u.created_at as conta_criada_em,
                   u.last_login_at as ultimo_acesso
              from users u
              left join schools s on s.id = u.school_id
              left join regional_directorates d on d.id = s.directorate_id
             where u.id = :userId
            """;

    private static final String PENDING_SQL = """
            select r.id, r.user_id, u.name, u.email, r.requested_at
              from data_deletion_requests r join users u on u.id = r.user_id
             where r.status = 'PENDING'
             order by r.requested_at
            """;

    /**
     * Anonimização (D2): dados que identificam o titular. Certificados ficam como estão (D7).
     * Progresso, matrículas e tentativas ficam ligados a um usuário sem nome nem e-mail.
     */
    static final List<String> ANONYMIZE_SQL = List.of(
            "delete from lesson_notes where user_id = :userId",
            "delete from notifications where user_id = :userId",
            "delete from password_reset_tokens where user_id = :userId",
            "delete from refresh_tokens where user_id = :userId",
            "delete from signup_requests where email = :oldEmail",
            "update user_consents set user_agent = null where user_id = :userId",
            """
            update email_outbox
               set to_email = :newEmail, html_body = null, text_body = null,
                   status = case when status = 'PENDING' then 'CANCELLED' else status end,
                   last_error = case when status = 'PENDING' then 'Dados do titular anonimizados.' else last_error end
             where to_email = :oldEmail or ref_id = :userId
            """,
            """
            update users
               set name = 'Usuário removido', email = :newEmail, functional_id = null, school_id = null,
                   active = false, password_hash = :passwordHash, updated_at = :now
             where id = :userId
            """);

    private final NamedParameterJdbcTemplate jdbc;

    public PrivacyStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    // ------------------------------------------------------------------ pedidos

    public Optional<Instant> pendingSince(UUID userId) {
        return jdbc.query("""
                select requested_at from data_deletion_requests where user_id = :userId and status = 'PENDING'
                """, params(userId), (rs, row) -> rs.getObject(1, OffsetDateTime.class).toInstant())
                .stream().findFirst();
    }

    public boolean isAnonymized(UUID userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from data_deletion_requests where user_id = :userId and status = 'COMPLETED')
                """, params(userId), Boolean.class));
    }

    /** false = já havia um pedido aberto (índice uq_data_deletion_requests_pending). */
    public boolean insertRequest(UUID userId, Instant now) {
        return jdbc.update("""
                insert into data_deletion_requests (user_id, requested_at) values (:userId, :now)
                on conflict (user_id) where status = 'PENDING' do nothing
                """, params(userId).addValue("now", timestamp(now))) > 0;
    }

    /** Só o próprio titular cancela o pedido aberto. */
    public boolean cancelRequest(UUID userId, Instant now) {
        return jdbc.update("""
                update data_deletion_requests set status = 'CANCELLED', resolved_at = :now, resolved_by = :userId
                 where user_id = :userId and status = 'PENDING'
                """, params(userId).addValue("now", timestamp(now))) > 0;
    }

    public List<DeletionRequestResponse> pending() {
        return jdbc.query(PENDING_SQL, (rs, row) -> new DeletionRequestResponse(
                rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("name"),
                rs.getString("email"), rs.getObject("requested_at", OffsetDateTime.class).toInstant()));
    }

    /** Trava o pedido aberto até o fim da transação: duas efetivações simultâneas entram em fila. Devolve o titular. */
    public Optional<UUID> lockPending(UUID requestId) {
        return jdbc.query("""
                select user_id from data_deletion_requests where id = :id and status = 'PENDING' for update
                """, new MapSqlParameterSource("id", requestId), (rs, row) -> rs.getObject(1, UUID.class))
                .stream().findFirst();
    }

    public void markCompleted(UUID requestId, UUID adminId, Instant now) {
        jdbc.update("""
                update data_deletion_requests set status = 'COMPLETED', resolved_at = :now, resolved_by = :adminId
                 where id = :id
                """, new MapSqlParameterSource("id", requestId)
                .addValue("adminId", adminId).addValue("now", timestamp(now)));
    }

    // ------------------------------------------------------------------ exportação e anonimização

    public Map<String, Object> profile(UUID userId) {
        return jdbc.queryForList(PROFILE_SQL, params(userId)).stream().findFirst().orElse(Map.of());
    }

    public List<Map<String, Object>> section(String name, UUID userId) {
        return jdbc.queryForList(EXPORT_SQL.get(name), params(userId));
    }

    public String email(UUID userId) {
        return jdbc.queryForObject("select email from users where id = :userId", params(userId), String.class);
    }

    public void anonymize(UUID userId, String oldEmail, String newEmail, String passwordHash, Instant now) {
        MapSqlParameterSource params = params(userId)
                .addValue("oldEmail", oldEmail)
                .addValue("newEmail", newEmail)
                .addValue("passwordHash", passwordHash)
                .addValue("now", timestamp(now));
        ANONYMIZE_SQL.forEach(sql -> jdbc.update(sql, params));
    }

    private static MapSqlParameterSource params(UUID userId) {
        return new MapSqlParameterSource("userId", userId);
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
