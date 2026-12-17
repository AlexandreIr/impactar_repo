package br.com.impactar.quiz;

import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.quiz.dto.QuizAttemptRequest;
import br.com.impactar.quiz.dto.QuizAttemptResponse;
import br.com.impactar.quiz.dto.QuizEditorRequest;
import br.com.impactar.quiz.dto.QuizEditorResponse;
import br.com.impactar.quiz.dto.StudentQuizResponse;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADMIN e INSTRUCTOR (/instructor/**):
 * GET  /api/instructor/courses/{id}/quiz          -> com gabarito
 * PUT  /api/instructor/courses/{id}/quiz          -> substitui a avaliação inteira
 *
 * Todos os perfis, matriculados e com todas as aulas concluídas:
 * GET  /api/learning/courses/{id}/quiz            -> sem gabarito
 * POST /api/learning/courses/{id}/quiz/attempts   -> { answers: { questão: alternativa } }
 */
@RestController
public class QuizController {

    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/instructor/courses/{id}/quiz")
    public QuizEditorResponse edit(@PathVariable("id") UUID courseId, CurrentUser user) {
        return service.edit(courseId, user);
    }

    @PutMapping("/instructor/courses/{id}/quiz")
    public QuizEditorResponse save(@PathVariable("id") UUID courseId,
                                   @Valid @RequestBody QuizEditorRequest request,
                                   CurrentUser user) {
        return service.save(courseId, request, user);
    }

    @GetMapping("/learning/courses/{id}/quiz")
    public StudentQuizResponse open(@PathVariable("id") UUID courseId, CurrentUser user) {
        return service.open(courseId, user);
    }

    @PostMapping("/learning/courses/{id}/quiz/attempts")
    public QuizAttemptResponse submit(@PathVariable("id") UUID courseId,
                                      @Valid @RequestBody QuizAttemptRequest request,
                                      CurrentUser user) {
        return service.submit(courseId, request.answers(), user);
    }
}
