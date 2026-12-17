package br.com.impactar.invite;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.invite.dto.CreateInviteRequest;
import br.com.impactar.invite.dto.CreatedInviteResponse;
import br.com.impactar.invite.dto.InviteResponse;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.RegionalDirectorateRepository;
import br.com.impactar.organization.SchoolRef;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.shared.Text;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Convites: criação, lista e revogação pelo admin; consulta pela página pública de cadastro. */
@Service
public class InviteService {

    static final int PAGE_SIZE = 20;
    static final String INVALID_INVITE = "Convite inválido ou expirado.";

    private static final Logger log = LoggerFactory.getLogger(InviteService.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MAX_TOKEN_LENGTH = 100;
    private static final int SCHOOL_LIMIT = 20;
    private static final int MIN_TERM = 2;

    private final InviteLinkRepository repository;
    private final RegionalDirectorateRepository directorateRepository;
    private final SchoolRepository schoolRepository;
    private final Clock clock;
    private final AuditLog auditLog;
    private final String inviteBaseUrl;

    public InviteService(InviteLinkRepository repository,
                         RegionalDirectorateRepository directorateRepository,
                         SchoolRepository schoolRepository,
                         Clock clock,
                         AuditLog auditLog,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this.repository = repository;
        this.directorateRepository = directorateRepository;
        this.schoolRepository = schoolRepository;
        this.clock = clock;
        this.auditLog = auditLog;
        this.inviteBaseUrl = frontendUrl.replaceAll("/+$", "") + "/convite/";
    }

    // ------------------------------------------------------------------ admin

    @Transactional
    public CreatedInviteResponse create(CreateInviteRequest request, CurrentUser admin) {
        Instant now = clock.instant();
        String rawToken = ResetTokens.generate();
        InviteLink invite = repository.save(new InviteLink(
                ResetTokens.hash(rawToken),
                request.label().trim(),
                findDirectorate(request.directorateId()),
                normalizeDomain(request.allowedEmailDomain()),
                request.maxUses(),
                endOfDay(request.validUntil(), now),
                admin.id(),
                now));
        log.info("Convite {} criado", invite.getId());
        auditLog.record(AuditAction.INVITE_CREATED, invite.getId(), invite.getLabel(), describe(invite, request));
        return new CreatedInviteResponse(InviteResponse.from(invite, now), inviteBaseUrl + rawToken);
    }

    @Transactional(readOnly = true)
    public PageResponse<InviteResponse> list(int page) {
        Instant now = clock.instant();
        PageRequest pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(repository.findAll(pageable).map(invite -> InviteResponse.from(invite, now)));
    }

    /** Vale na hora: bloqueia novos cadastros e as confirmações pendentes. Idempotente. */
    @Transactional
    public InviteResponse revoke(UUID id) {
        InviteLink invite = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Convite não encontrado."));
        Instant now = clock.instant();
        if (invite.getRevokedAt() == null) {
            auditLog.record(AuditAction.INVITE_REVOKED, id, invite.getLabel(), null);
        }
        invite.revoke(now);
        log.info("Convite {} revogado", id);
        return InviteResponse.from(invite, now);
    }

    // ------------------------------------------------------------------ página pública

    /** Mesmo erro para convite inexistente, expirado, esgotado ou revogado. */
    @Transactional(readOnly = true)
    public InviteLink findUsable(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > MAX_TOKEN_LENGTH) {
            throw ApiException.notFound(INVALID_INVITE);
        }
        return repository.findByTokenHash(ResetTokens.hash(rawToken))
                .filter(invite -> invite.isUsable(clock.instant()))
                .orElseThrow(() -> ApiException.notFound(INVALID_INVITE));
    }

    /** Até 20 escolas permitidas pelo convite, por nome da escola ou da diretoria. */
    @Transactional(readOnly = true)
    public List<SchoolRef> searchSchools(String rawToken, String search) {
        InviteLink invite = findUsable(rawToken);
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        if (term.length() < MIN_TERM) {
            return List.of();
        }
        String escaped = Text.escapeLike(term);
        PageRequest limit = PageRequest.of(0, SCHOOL_LIMIT);
        return invite.getDirectorate() == null
                ? schoolRepository.searchRefs(escaped, limit)
                : schoolRepository.searchRefsInDirectorate(invite.getDirectorate().getId(), escaped, limit);
    }

    // ------------------------------------------------------------------ apoio

    /** "Geral; permanente; sem limite de usos". Nunca o link nem o token. */
    private static String describe(InviteLink invite, CreateInviteRequest request) {
        return (invite.getDirectorate() == null ? "Geral" : invite.getDirectorate().getName())
                + (request.validUntil() == null ? "; permanente" : "; válido até " + DATE.format(request.validUntil()))
                + (invite.getMaxUses() == null ? "; sem limite de usos" : "; até " + invite.getMaxUses() + " uso(s)");
    }

    private RegionalDirectorate findDirectorate(UUID directorateId) {
        if (directorateId == null) {
            return null;
        }
        return directorateRepository.findById(directorateId)
                .orElseThrow(() -> ApiException.badRequest("Diretoria de ensino não encontrada."));
    }

    /** O convite vale até o fim do dia escolhido, em São Paulo. */
    private static Instant endOfDay(LocalDate validUntil, Instant now) {
        if (validUntil == null) {
            return null;
        }
        if (validUntil.isBefore(LocalDate.ofInstant(now, ZONE))) {
            throw ApiException.badRequest("A validade não pode estar no passado.");
        }
        return validUntil.plusDays(1).atStartOfDay(ZONE).toInstant();
    }

    private static String normalizeDomain(String domain) {
        String value = Text.trimToNull(domain);
        if (value == null) {
            return null;
        }
        return (value.startsWith("@") ? value.substring(1) : value).toLowerCase(Locale.ROOT);
    }
}
