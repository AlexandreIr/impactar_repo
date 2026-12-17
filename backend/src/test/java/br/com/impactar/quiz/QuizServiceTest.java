package br.com.impactar.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.certificate.Certificate;
import br.com.impactar.certificate.CertificateIssuer;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseAccessGuard;
import br.com.impactar.learning.LearningService;
import br.com.impactar.quiz.dto.QuizAttemptResponse;
import br.com.impactar.quiz.dto.QuizEditorRequest;
import br.com.impactar.quiz.dto.QuizEditorResponse;
import br.com.impactar.quiz.dto.QuizEditorResponse.Option;
import br.com.impactar.quiz.dto.QuizEditorResponse.Question;
import br.com.impactar.quiz.dto.QuizStatus;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class QuizServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T18:00:00Z");

    private final QuizStore store = mock(QuizStore.class);
    private final CourseAccessGuard guard = mock(CourseAccessGuard.class);
    private final LearningService learningService = mock(LearningService.class);
    private final CertificateIssuer certificateIssuer = mock(CertificateIssuer.class);
    private final AuditLog auditLog = mock(AuditLog.class);
    private final QuizService service = new QuizService(
            store, guard, learningService, certificateIssuer, Clock.fixed(NOW, ZoneOffset.UTC), auditLog);

    private final CurrentUser ana = new CurrentUser(UUID.randomUUID(), Role.STUDENT);
    private final UUID courseId = UUID.randomUUID();
    private final Question first = question("2 + 2?");
    private final Question second = question("3 + 3?");

    /** A primeira alternativa é a certa. */
    private static Question question(String statement) {
        return new Question(UUID.randomUUID(), statement, List.of(
                new Option(UUID.randomUUID(), "certa", true), new Option(UUID.randomUUID(), "errada", false)));
    }

    private static UUID option(Question question, int index) {
        return question.options().get(index).id();
    }

    @BeforeEach
    void setUp() {
        User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
        when(guard.course(courseId, ana)).thenReturn(new Course(instructor, "Didática", null, null, 10));
        when(store.find(courseId)).thenReturn(Optional.of(
                new QuizEditorResponse(true, 70, List.of(first, second))));
        when(store.status(ana.id(), courseId)).thenReturn(Optional.of(new QuizStatus(70, 2, null, 0, false)));
    }

    private void assertRefused(HttpStatus status, Runnable action) {
        assertEquals(status, assertThrows(ApiException.class, action::run).getStatus());
        verify(store, never()).insertAttempt(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), any());
    }

    @Test
    void approvalRecordsTheAttemptAndIssuesTheCertificate() {
        when(certificateIssuer.issuePending(ana.id())).thenReturn(List.of(mock(Certificate.class)));

        QuizAttemptResponse result = service.submit(courseId,
                Map.of(first.id(), option(first, 0), second.id(), option(second, 0)), ana);

        assertTrue(result.passed());
        assertTrue(result.certificateIssued());
        assertEquals(100, result.score());
        verify(store).insertAttempt(ana.id(), courseId, 2, 2, 100, 70, true, NOW);
    }

    @Test
    void failureTellsWhichQuestionsWereWrongAndIssuesNothing() {
        QuizAttemptResponse result = service.submit(courseId,
                Map.of(first.id(), option(first, 0), second.id(), option(second, 1)), ana);

        assertFalse(result.passed());
        assertEquals(50, result.score());
        assertEquals(List.of(second.id()), result.wrongQuestionIds());
        verify(store).insertAttempt(ana.id(), courseId, 1, 2, 50, 70, false, NOW);
        verify(certificateIssuer, never()).issuePending(any());
    }

    @Test
    void everyQuestionMustBeAnswered() {
        assertRefused(HttpStatus.BAD_REQUEST,
                () -> service.submit(courseId, Map.of(first.id(), option(first, 0)), ana));
    }

    @Test
    void answersToAnOldVersionAreRefused() {
        assertRefused(HttpStatus.CONFLICT,
                () -> service.submit(courseId, Map.of(UUID.randomUUID(), UUID.randomUUID()), ana));
        assertRefused(HttpStatus.CONFLICT, () -> service.submit(courseId,
                Map.of(first.id(), UUID.randomUUID(), second.id(), option(second, 0)), ana));
    }

    @Test
    void cannotSubmitBeforeFinishingTheLessons() {
        when(learningService.courseReadyForQuiz(courseId, ana))
                .thenThrow(ApiException.forbidden("Conclua todas as aulas para fazer a avaliação."));

        assertRefused(HttpStatus.FORBIDDEN, () -> service.submit(courseId, Map.of(), ana));
    }

    @Test
    void passingUsesTheExactRatioNotTheRoundedScore() {
        assertTrue(QuizService.isPassing(7, 10, 70));
        assertFalse(QuizService.isPassing(2, 3, 67));   // 66,67%
        assertEquals(66, QuizService.score(2, 3));
    }

    @Test
    void defaultsToSeventyPercentAndInactive() {
        when(store.find(courseId)).thenReturn(Optional.empty());

        assertEquals(new QuizEditorResponse(false, 70, List.of()), service.edit(courseId, ana));
    }

    // ------------------------------------------------------------------ editor

    private static QuizEditorRequest.Question draft(String statement, boolean... correct) {
        List<QuizEditorRequest.Option> options = new java.util.ArrayList<>();
        for (int i = 0; i < correct.length; i++) {
            options.add(new QuizEditorRequest.Option(correct[i] ? "certa" : "errada", correct[i]));
        }
        return new QuizEditorRequest.Question(statement, options);
    }

    @Test
    void refusesActiveQuizWithoutQuestionsAndQuestionsWithoutExactlyOneAnswer() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.save(courseId, new QuizEditorRequest(true, 70, List.of()), ana)).getStatus());
        for (QuizEditorRequest.Question invalid : List.of(draft("x", false, false), draft("x", true, true))) {
            ApiException ex = assertThrows(ApiException.class,
                    () -> service.save(courseId, new QuizEditorRequest(true, 70, List.of(invalid)), ana));
            assertEquals("Marque uma alternativa certa na questão 1.", ex.getMessage());
        }
        verify(store, never()).saveSettings(any(), anyBoolean(), anyInt(), any());
    }

    @Test
    void changingOnlyThePassingScoreKeepsTheQuestions() {
        List<QuizEditorRequest.Question> same = List.of(draft("2 + 2?", true, false), draft("3 + 3?", true, false));

        service.save(courseId, new QuizEditorRequest(true, 80, same), ana);
        verify(store).saveSettings(courseId, true, 80, NOW);
        verify(store, never()).replaceQuestions(any(), any());
        verify(auditLog).record(AuditAction.QUIZ_CHANGED, courseId, "Didática",
                "Ativa; nota mínima 80%; 2 questão(ões)");

        List<QuizEditorRequest.Question> edited = List.of(draft("2 + 2?", true, false));
        service.save(courseId, new QuizEditorRequest(true, 80, edited), ana);
        verify(store).replaceQuestions(courseId, edited);
    }
}
