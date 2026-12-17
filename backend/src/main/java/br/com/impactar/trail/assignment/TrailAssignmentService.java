package br.com.impactar.trail.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.certificate.CertificateIssuer;
import br.com.impactar.notice.NoticeKind;
import br.com.impactar.notice.NoticeService;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.trail.Trail;
import br.com.impactar.trail.TrailRepository;
import br.com.impactar.trail.assignment.TrailAssignmentStore.AudienceMember;
import br.com.impactar.trail.assignment.dto.AssignmentRequest;
import br.com.impactar.trail.assignment.dto.AssignmentResponse;
import br.com.impactar.trail.assignment.dto.AssignmentResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atribuição de trilha a alunos ativos por diretoria, escola ou usuário (S3-01, D4).
 *
 * Reaplicar alcança quem entrou depois. Quem já tem a trilha como obrigatória não muda,
 * nem o prazo: para trocar o prazo de um aluno, remova a atribuição dele e atribua de novo.
 */
@Service
public class TrailAssignmentService {

    static final int MAX_STUDENTS = 2000;
    static final int PAGE_SIZE = 20;

    private static final Logger log = LoggerFactory.getLogger(TrailAssignmentService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TrailRepository trailRepository;
    private final TrailAssignmentStore store;
    private final NoticeService noticeService;
    private final CertificateIssuer certificateIssuer;
    private final Clock clock;
    private final AuditLog auditLog;

    public TrailAssignmentService(TrailRepository trailRepository,
                                  TrailAssignmentStore store,
                                  NoticeService noticeService,
                                  CertificateIssuer certificateIssuer,
                                  Clock clock,
                                  AuditLog auditLog) {
        this.trailRepository = trailRepository;
        this.store = store;
        this.noticeService = noticeService;
        this.certificateIssuer = certificateIssuer;
        this.clock = clock;
        this.auditLog = auditLog;
    }

    /** Alunos que serão gravados (novos + promovidos a obrigatória) e o resumo para a tela. */
    private record Plan(List<UUID> affected, AssignmentResult result) {
    }

    @Transactional(readOnly = true)
    public AssignmentResult preview(UUID trailId, AssignmentRequest request) {
        Trail trail = trailRepository.findById(trailId).orElseThrow(TrailAssignmentService::trailNotFound);
        validate(trail, request);
        return plan(trailId, request).result();
    }

    @Transactional
    public AssignmentResult assign(UUID trailId, AssignmentRequest request, CurrentUser admin) {
        // Trava a trilha: clique duplo ou dois admins ao mesmo tempo não geram avisos repetidos
        Trail trail = trailRepository.findForUpdate(trailId).orElseThrow(TrailAssignmentService::trailNotFound);
        validate(trail, request);

        Plan plan = plan(trailId, request);
        if (!plan.affected().isEmpty()) {
            store.assign(trailId, plan.affected(), request.mandatory(), request.dueDate(), admin.id(), clock.instant());
            noticeService.notifyAll(plan.affected(), NoticeKind.TRAIL_ASSIGNED,
                    "Você recebeu a trilha " + trail.getTitle(), noticeBody(request), "/trilhas/" + trailId);
            // Concluiu todos os cursos antes de receber a trilha: o certificado sai agora
            store.concludedWithoutCertificate(trailId, plan.affected()).forEach(certificateIssuer::issuePending);
        }
        AssignmentResult result = plan.result();
        if (!plan.affected().isEmpty()) {
            auditLog.record(AuditAction.TRAIL_ASSIGNED, trailId, trail.getTitle(), describe(request, result));
        }
        log.info("Trilha {} atribuída: {} nova(s), {} promovida(s), {} já obrigatória(s), {} ignorada(s)", trailId,
                result.newEnrollments(), result.upgraded(), result.alreadyMandatory(), result.skipped());
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssignmentResponse> list(UUID trailId, String search, AssignmentStatus status, int page) {
        if (!trailRepository.existsById(trailId)) {
            throw trailNotFound();
        }
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        int number = Math.max(page, 0);
        LocalDate today = AssignmentStatus.today(clock);

        long total = store.count(trailId, term, status, today);
        List<AssignmentResponse> content = total == 0
                ? List.of()
                : store.list(trailId, term, status, today, PAGE_SIZE, (long) number * PAGE_SIZE);
        int totalPages = (int) ((total + PAGE_SIZE - 1) / PAGE_SIZE);
        return new PageResponse<>(content, number, PAGE_SIZE, total, totalPages);
    }

    /** Tira a obrigatoriedade e o prazo. Matrícula, progresso e certificado continuam. */
    @Transactional
    public void unassign(UUID trailId, UUID userId) {
        Trail trail = trailRepository.findById(trailId).orElseThrow(TrailAssignmentService::trailNotFound);
        if (!store.unassign(trailId, userId)) {
            throw ApiException.notFound("Este aluno não tem a trilha atribuída.");
        }
        auditLog.recordForUser(AuditAction.TRAIL_UNASSIGNED, trailId, trail.getTitle(), userId, null);
    }

    private void validate(Trail trail, AssignmentRequest request) {
        if (!trail.isPublished()) {
            throw ApiException.badRequest("Publique a trilha antes de atribuí-la.");
        }
        if (request.dueDate() == null) {
            return;
        }
        if (!request.mandatory()) {
            throw ApiException.badRequest("O prazo só vale para trilha obrigatória.");
        }
        if (request.dueDate().isBefore(AssignmentStatus.today(clock))) {
            throw ApiException.badRequest("O prazo não pode estar no passado.");
        }
    }

    private Plan plan(UUID trailId, AssignmentRequest request) {
        List<AudienceMember> audience = store.audience(request.target(), new LinkedHashSet<>(request.ids()));
        List<UUID> eligible = audience.stream().filter(AudienceMember::eligible).map(AudienceMember::id).toList();
        if (eligible.size() > MAX_STUDENTS) {
            throw ApiException.badRequest(
                    "A seleção tem " + eligible.size() + " alunos. O limite é de 2.000 por atribuição: divida por escola.");
        }

        Map<UUID, Boolean> existing = eligible.isEmpty() ? Map.of() : store.existing(trailId, eligible);
        List<UUID> affected = new ArrayList<>();
        int created = 0;
        int upgraded = 0;
        int alreadyMandatory = 0;
        int skipped = audience.size() - eligible.size();

        for (UUID userId : eligible) {
            Boolean mandatory = existing.get(userId);
            if (mandatory == null) {
                created++;
                affected.add(userId);
            } else if (mandatory) {
                alreadyMandatory++;
            } else if (request.mandatory()) {
                upgraded++;
                affected.add(userId);
            } else {
                skipped++;
            }
        }
        return new Plan(affected, new AssignmentResult(created, upgraded, alreadyMandatory, skipped));
    }

    /** "12 aluno(s), por escola; obrigatória; prazo 28/02/2027". */
    private static String describe(AssignmentRequest request, AssignmentResult result) {
        String target = switch (request.target()) {
            case DIRECTORATE -> "por diretoria";
            case SCHOOL -> "por escola";
            case USERS -> "por seleção";
        };
        return (result.newEnrollments() + result.upgraded()) + " aluno(s), " + target
                + (request.mandatory() ? "; obrigatória" : "; opcional")
                + (request.dueDate() == null ? "" : "; prazo " + request.dueDate().format(DATE));
    }

    private static String noticeBody(AssignmentRequest request) {
        if (!request.mandatory()) {
            return null;
        }
        return request.dueDate() == null
                ? "Trilha obrigatória."
                : "Trilha obrigatória. Prazo: " + request.dueDate().format(DATE) + ".";
    }

    private static ApiException trailNotFound() {
        return ApiException.notFound("Trilha não encontrada.");
    }
}
