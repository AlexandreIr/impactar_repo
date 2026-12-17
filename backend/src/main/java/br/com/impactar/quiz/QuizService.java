package br.com.impactar.quiz;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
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
import br.com.impactar.quiz.dto.StudentQuizResponse;
import br.com.impactar.shared.ApiException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avaliação do curso (S4-03): opcional, múltipla escolha com uma alternativa certa,
 * nota mínima por curso e tentativas ilimitadas. Só existe no curso, não na trilha.
 */
@Service
public class QuizService {

    public static final int DEFAULT_PASSING_SCORE = 70;

    private static final QuizEditorResponse EMPTY = new QuizEditorResponse(false, DEFAULT_PASSING_SCORE, List.of());

    private final QuizStore store;
    private final CourseAccessGuard guard;
    private final LearningService learningService;
    private final CertificateIssuer certificateIssuer;
    private final Clock clock;
    private final AuditLog auditLog;

    public QuizService(QuizStore store,
                       CourseAccessGuard guard,
                       LearningService learningService,
                       CertificateIssuer certificateIssuer,
                       Clock clock,
                       AuditLog auditLog) {
        this.store = store;
        this.guard = guard;
        this.learningService = learningService;
        this.certificateIssuer = certificateIssuer;
        this.clock = clock;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------ editor

    /** Admin em qualquer curso; instrutor só nos próprios. */
    @Transactional(readOnly = true)
    public QuizEditorResponse edit(UUID courseId, CurrentUser user) {
        guard.course(courseId, user);
        return store.find(courseId).orElse(EMPTY);
    }

    @Transactional
    public QuizEditorResponse save(UUID courseId, QuizEditorRequest request, CurrentUser user) {
        Course course = guard.course(courseId, user);
        if (request.active() && request.questions().isEmpty()) {
            throw ApiException.badRequest("Adicione pelo menos uma questão antes de ativar a avaliação.");
        }
        List<QuizEditorRequest.Question> questions = request.questions().stream().map(QuizService::normalize).toList();
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).options().stream().filter(QuizEditorRequest.Option::correct).count() != 1) {
                throw ApiException.badRequest("Marque uma alternativa certa na questão " + (i + 1) + ".");
            }
        }

        QuizEditorResponse previous = store.find(courseId).orElse(EMPTY);
        store.saveSettings(courseId, request.active(), request.passingScore(), clock.instant());
        // Só a nota mínima mudou: mantém os ids para não derrubar quem está respondendo
        QuizEditorResponse current = store.find(courseId).orElseThrow();
        boolean questionsChanged = !sameQuestions(current.questions(), questions);
        if (questionsChanged) {
            store.replaceQuestions(courseId, questions);
        }
        if (questionsChanged || previous.active() != request.active()
                || previous.passingScore() != request.passingScore()) {
            auditLog.record(AuditAction.QUIZ_CHANGED, courseId, course.getTitle(),
                    (request.active() ? "Ativa" : "Inativa") + "; nota mínima " + request.passingScore() + "%; "
                            + questions.size() + " questão(ões)" + (questionsChanged ? "; questões alteradas" : ""));
        }
        return store.find(courseId).orElseThrow();
    }

    private static QuizEditorRequest.Question normalize(QuizEditorRequest.Question question) {
        return new QuizEditorRequest.Question(question.statement().strip(), question.options().stream()
                .map(option -> new QuizEditorRequest.Option(option.text().strip(), option.correct()))
                .toList());
    }

    private static boolean sameQuestions(List<Question> current, List<QuizEditorRequest.Question> next) {
        return next.equals(current.stream()
                .map(question -> new QuizEditorRequest.Question(question.statement(), question.options().stream()
                        .map(option -> new QuizEditorRequest.Option(option.text(), option.correct()))
                        .toList()))
                .toList());
    }

    // ------------------------------------------------------------------ aluno

    @Transactional(readOnly = true)
    public StudentQuizResponse open(UUID courseId, CurrentUser user) {
        Course course = learningService.courseReadyForQuiz(courseId, user);
        QuizStatus status = activeStatus(courseId, user);
        List<StudentQuizResponse.Question> questions = store.find(courseId).orElseThrow().questions().stream()
                .map(question -> new StudentQuizResponse.Question(
                        question.id(), question.statement(), question.options().stream()
                        .map(option -> new StudentQuizResponse.Option(option.id(), option.text()))
                        .toList()))
                .toList();
        return new StudentQuizResponse(courseId, course.getTitle(), status.passingScore(),
                status.passed(), status.bestScore(), status.attempts(), questions);
    }

    /** Corrige, registra a tentativa e, se aprovado, emite os certificados conquistados. */
    @Transactional
    public QuizAttemptResponse submit(UUID courseId, Map<UUID, UUID> answers, CurrentUser user) {
        learningService.courseReadyForQuiz(courseId, user);
        int passingScore = activeStatus(courseId, user).passingScore();
        List<Question> questions = store.find(courseId).orElseThrow().questions();

        Set<UUID> questionIds = questions.stream().map(Question::id).collect(Collectors.toSet());
        if (!questionIds.containsAll(answers.keySet())) {
            throw changed();
        }
        List<UUID> wrong = new ArrayList<>();
        for (Question question : questions) {
            UUID chosen = answers.get(question.id());
            if (chosen == null) {
                throw ApiException.badRequest("Responda todas as questões.");
            }
            Option option = question.options().stream()
                    .filter(item -> item.id().equals(chosen))
                    .findFirst()
                    .orElseThrow(QuizService::changed);
            if (!option.correct()) {
                wrong.add(question.id());
            }
        }

        int total = questions.size();
        int correct = total - wrong.size();
        boolean passed = isPassing(correct, total, passingScore);
        int score = score(correct, total);
        store.insertAttempt(user.id(), courseId, correct, total, score, passingScore, passed, clock.instant());
        boolean certificateIssued = passed && !certificateIssuer.issuePending(user.id()).isEmpty();
        return new QuizAttemptResponse(score, correct, total, passingScore, passed, wrong, certificateIssued);
    }

    private QuizStatus activeStatus(UUID courseId, CurrentUser user) {
        return store.status(user.id(), courseId)
                .orElseThrow(() -> ApiException.notFound("Este curso não tem avaliação."));
    }

    private static ApiException changed() {
        return ApiException.conflict("A avaliação foi atualizada. Recarregue a página e responda de novo.");
    }

    /** Percentual arredondado para baixo: a nota exibida nunca parece maior que a real. */
    static int score(int correct, int total) {
        return correct * 100 / total;
    }

    static boolean isPassing(int correct, int total, int passingScore) {
        return correct * 100 >= passingScore * total;
    }
}
