/** Avaliação com gabarito (admin e instrutor). */
export interface QuizEditor {
  active: boolean;
  /** Nota mínima, em %. */
  passingScore: number;
  questions: { id: string; statement: string; options: { id: string; text: string; correct: boolean }[] }[];
}

export interface QuizEditorInput {
  active: boolean;
  passingScore: number;
  questions: { statement: string; options: { text: string; correct: boolean }[] }[];
}

/** Situação da avaliação ativa para o aluno. */
export interface QuizStatus {
  passingScore: number;
  questionCount: number;
  /** null = ainda não fez. */
  bestScore: number | null;
  attempts: number;
  passed: boolean;
}

/** Avaliação para o aluno responder: sem gabarito. */
export interface StudentQuiz {
  courseId: string;
  courseTitle: string;
  passingScore: number;
  passed: boolean;
  bestScore: number | null;
  attempts: number;
  questions: { id: string; statement: string; options: { id: string; text: string }[] }[];
}

export interface QuizResult {
  score: number;
  correctAnswers: number;
  totalQuestions: number;
  passingScore: number;
  passed: boolean;
  wrongQuestionIds: string[];
  certificateIssued: boolean;
}
