package br.com.impactar.audit;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import br.com.impactar.audit.dto.AuditEntryResponse;
import br.com.impactar.shared.Text;
import br.com.impactar.user.Role;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** SQL do log de auditoria: inclui, consulta e apaga os vencidos. Não existe alteração. */
@Repository
public class AuditStore {

    private static final String INSERT_SQL = """
            insert into audit_logs (actor_id, actor_role, action, target_id, target_label, target_user_id, details)
            values (:actorId, :actorRole, :action, :targetId, :targetLabel, :targetUserId, :details)
            """;

    private static final String FROM_SQL = """
              from audit_logs a
              left join users actor on actor.id = a.actor_id
              left join users target on target.id = a.target_user_id
             where true
            """;

    private static final String SELECT_SQL = """
            select a.id, a.created_at, a.actor_role, a.action, a.target_label, a.target_user_id, a.details,
                   actor.name as actor_name, target.name as target_name
            """ + FROM_SQL;

    private static final String COUNT_SQL = "select count(*)\n" + FROM_SQL;

    private static final String CATEGORY_FILTER = " and a.action in (:actions)\n";
    private static final String FROM_FILTER = " and a.created_at >= :from\n";
    private static final String TO_FILTER = " and a.created_at < :to\n";
    private static final String SEARCH_FILTER = """
             and (actor.name ilike :search or actor.email ilike :search
                  or target.name ilike :search or target.email ilike :search
                  or a.target_label ilike :search)
            """;
    private static final String PAGE_SQL = " order by a.created_at desc, a.id desc limit :limit offset :offset";

    private final NamedParameterJdbcTemplate jdbc;

    public AuditStore(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(dataSource);
    }

    /** created_at fica com o now() do banco. */
    public void insert(UUID actorId, Role actorRole, AuditAction action, UUID targetId, String targetLabel,
                       UUID targetUserId, String details) {
        jdbc.update(INSERT_SQL, new MapSqlParameterSource("actorId", actorId)
                .addValue("actorRole", actorRole.name())
                .addValue("action", action.name())
                .addValue("targetId", targetId)
                .addValue("targetLabel", targetLabel)
                .addValue("targetUserId", targetUserId)
                .addValue("details", details));
    }

    public long count(AuditFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        Long total = jdbc.queryForObject(COUNT_SQL + where(filter, params), params, Long.class);
        return total == null ? 0 : total;
    }

    /** Mais recentes primeiro. */
    public List<AuditEntryResponse> list(AuditFilter filter, int limit, long offset) {
        MapSqlParameterSource params = new MapSqlParameterSource("limit", limit).addValue("offset", offset);
        return jdbc.query(SELECT_SQL + where(filter, params) + PAGE_SQL, params, (rs, row) -> new AuditEntryResponse(
                rs.getLong("id"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getString("actor_name"),
                Role.valueOf(rs.getString("actor_role")),
                AuditAction.valueOf(rs.getString("action")).label(),
                rs.getString("target_label"),
                rs.getObject("target_user_id") != null,
                rs.getString("target_name"),
                rs.getString("details")));
    }

    public int deleteBefore(Instant limit) {
        return jdbc.update("delete from audit_logs where created_at < :limit",
                new MapSqlParameterSource("limit", timestamp(limit)));
    }

    private static String where(AuditFilter filter, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder();
        if (filter.category() != null) {
            where.append(CATEGORY_FILTER);
            params.addValue("actions", AuditAction.namesOf(filter.category()));
        }
        if (filter.from() != null) {
            where.append(FROM_FILTER);
            params.addValue("from", timestamp(filter.from()));
        }
        if (filter.to() != null) {
            where.append(TO_FILTER);
            params.addValue("to", timestamp(filter.to()));
        }
        if (filter.search() != null) {
            where.append(SEARCH_FILTER);
            params.addValue("search", "%" + Text.escapeLike(filter.search()) + "%");
        }
        return where.toString();
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
