package br.com.impactar.trail.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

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
import br.com.impactar.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TrailAssignmentServiceTest {

    /** 05/01/2027 às 01:00 em UTC = 04/01/2027 às 22:00 em São Paulo. */
    private static final Instant NOW = Instant.parse("2027-01-05T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 4);
    private static final LocalDate DUE = LocalDate.of(2027, 2, 28);

    private final TrailRepository trailRepository = mock(TrailRepository.class);
    private final TrailAssignmentStore store = mock(TrailAssignmentStore.class);
    private final NoticeService noticeService = mock(NoticeService.class);
    private final CertificateIssuer certificateIssuer = mock(CertificateIssuer.class);
    private final AuditLog auditLog = mock(AuditLog.class);
    private final TrailAssignmentService service = new TrailAssignmentService(
            trailRepository, store, noticeService, certificateIssuer, Clock.fixed(NOW, ZoneOffset.UTC), auditLog);

    private final CurrentUser admin = new CurrentUser(UUID.randomUUID(), Role.ADMIN);
    private final UUID trailId = UUID.randomUUID();
    private final UUID schoolId = UUID.randomUUID();
    private final UUID newStudent = UUID.randomUUID();
    private final UUID selfEnrolled = UUID.randomUUID();
    private final UUID mandatory = UUID.randomUUID();
    private final UUID inactive = UUID.randomUUID();
    private final Trail trail = new Trail("Alfabetização", null, null, admin.id());

    @BeforeEach
    void setUp() {
        trail.setPublished(true);
        when(trailRepository.findById(trailId)).thenReturn(Optional.of(trail));
        when(trailRepository.findForUpdate(trailId)).thenReturn(Optional.of(trail));
        when(store.audience(any(), any())).thenReturn(List.of(
                new AudienceMember(newStudent, true),
                new AudienceMember(selfEnrolled, true),
                new AudienceMember(mandatory, true),
                new AudienceMember(inactive, false)));
        when(store.existing(eq(trailId), any())).thenReturn(Map.of(selfEnrolled, false, mandatory, true));
    }

    private AssignmentRequest request(boolean required, LocalDate dueDate) {
        return new AssignmentRequest(AssignmentTarget.SCHOOL, List.of(schoolId), required, dueDate);
    }

    private void assertBadRequest(AssignmentRequest request) {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> service.preview(trailId, request)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> service.assign(trailId, request, admin)).getStatus());
        verifyNothingSaved();
    }

    private void verifyNothingSaved() {
        verify(store, never()).assign(any(), any(), anyBoolean(), any(), any(), any());
        verify(noticeService, never()).notifyAll(any(), any(), anyString(), any(), any());
    }

    @Test
    void previewCountsWithoutSaving() {
        assertEquals(new AssignmentResult(1, 1, 1, 1), service.preview(trailId, request(true, DUE)));
        verifyNothingSaved();
    }

    @Test
    void assignSavesAndNotifiesOnlyNewAndUpgradedStudents() {
        assertEquals(new AssignmentResult(1, 1, 1, 1), service.assign(trailId, request(true, DUE), admin));

        List<UUID> affected = List.of(newStudent, selfEnrolled);
        verify(store).assign(trailId, affected, true, DUE, admin.id(), NOW);
        verify(noticeService).notifyAll(affected, NoticeKind.TRAIL_ASSIGNED, "Você recebeu a trilha Alfabetização",
                "Trilha obrigatória. Prazo: 28/02/2027.", "/trilhas/" + trailId);
    }

    @Test
    void studentWhoHadAlreadyConcludedEveryCourseGetsTheTrailCertificate() {
        when(store.concludedWithoutCertificate(trailId, List.of(newStudent, selfEnrolled)))
                .thenReturn(List.of(selfEnrolled));

        service.assign(trailId, request(true, DUE), admin);

        verify(certificateIssuer).issuePending(selfEnrolled);
        verify(certificateIssuer, never()).issuePending(newStudent);
    }

    @Test
    void repeatingTheAssignmentChangesNothingNotEvenTheDueDate() {
        when(store.existing(eq(trailId), any()))
                .thenReturn(Map.of(newStudent, true, selfEnrolled, true, mandatory, true));

        assertEquals(new AssignmentResult(0, 0, 3, 1),
                service.assign(trailId, request(true, DUE.plusDays(15)), admin));
        verifyNothingSaved();
    }

    @Test
    void optionalAssignmentNeverChangesExistingEnrollments() {
        assertEquals(new AssignmentResult(1, 0, 1, 2), service.assign(trailId, request(false, null), admin));

        verify(store).assign(trailId, List.of(newStudent), false, null, admin.id(), NOW);
    }

    @Test
    void dueDateUsesTheSaoPauloCalendar() {
        assertEquals(1, service.preview(trailId, request(true, TODAY)).newEnrollments());
        assertBadRequest(request(true, TODAY.minusDays(1)));
    }

    @Test
    void dueDateRequiresMandatoryTrail() {
        assertBadRequest(request(false, DUE));
    }

    @Test
    void draftTrailCannotBeAssigned() {
        trail.setPublished(false);
        assertBadRequest(request(true, null));
    }

    @Test
    void moreThanTwoThousandStudentsIsRejected() {
        when(store.audience(any(), any())).thenReturn(Stream
                .generate(() -> new AudienceMember(UUID.randomUUID(), true)).limit(2001).toList());
        assertBadRequest(request(true, null));
    }

    @Test
    void audienceWithoutStudentsSavesNothing() {
        when(store.audience(any(), any())).thenReturn(List.of(new AudienceMember(inactive, false)));

        assertEquals(new AssignmentResult(0, 0, 0, 1), service.assign(trailId, request(true, null), admin));
        verifyNothingSaved();
    }

    @Test
    void unassignOfUnknownStudentIsNotFound() {
        when(store.unassign(trailId, newStudent)).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class, () -> service.unassign(trailId, newStudent));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void listIsPagedWithNormalizedSearch() {
        when(trailRepository.existsById(trailId)).thenReturn(true);
        when(store.count(trailId, "ana", AssignmentStatus.ATRASADA, TODAY)).thenReturn(41L);
        when(store.list(trailId, "ana", AssignmentStatus.ATRASADA, TODAY, 20, 40L)).thenReturn(List.of());

        PageResponse<AssignmentResponse> page = service.list(trailId, " Ana ", AssignmentStatus.ATRASADA, 2);

        assertEquals(2, page.page());
        assertEquals(41, page.totalElements());
        assertEquals(3, page.totalPages());
        verify(store).list(trailId, "ana", AssignmentStatus.ATRASADA, TODAY, 20, 40L);
    }
}
