import { api } from "@/lib/api";
import type { QuizEditor, QuizEditorInput, QuizResult, StudentQuiz } from "@/types/quiz";

export const quizService = {
  // ---------------------------------------------------------------- admin e instrutor
  async edit(courseId: string): Promise<QuizEditor> {
    const { data } = await api.get<QuizEditor>(`/instructor/courses/${courseId}/quiz`);
    return data;
  },

  /** Substitui a avaliação inteira. */
  async save(courseId: string, input: QuizEditorInput): Promise<QuizEditor> {
    const { data } = await api.put<QuizEditor>(`/instructor/courses/${courseId}/quiz`, input);
    return data;
  },

  // ---------------------------------------------------------------- aluno
  /** 403 = faltam aulas; 404 = curso sem avaliação. */
  async open(courseId: string): Promise<StudentQuiz> {
    const { data } = await api.get<StudentQuiz>(`/learning/courses/${courseId}/quiz`);
    return data;
  },

  /** answers: questão → alternativa. 409 = a avaliação mudou enquanto a pessoa respondia. */
  async submit(courseId: string, answers: Record<string, string>): Promise<QuizResult> {
    const { data } = await api.post<QuizResult>(`/learning/courses/${courseId}/quiz/attempts`, { answers });
    return data;
  },
};
