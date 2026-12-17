import type { Material } from "@/types/course";
import type { QuizStatus } from "@/types/quiz";
import type { AssignmentStatus } from "@/types/trail";

export interface ProgressInfo {
  completedLessons: number;
  totalLessons: number;
  percent: number;
}

export interface CourseRef {
  id: string;
  title: string;
}

export interface CourseCard {
  id: string;
  title: string;
  description: string | null;
  thumbnailUrl: string | null;
  workloadHours: number | null;
  instructorName: string;
  enrolled: boolean;
  progress: ProgressInfo;
  /** Certificado emitido, ou 100% das aulas e nenhuma avaliação pendente. */
  completed: boolean;
  /** Faltam pré-requisitos. */
  locked: boolean;
  missingPrerequisites: CourseRef[];
}

/** Trilha obrigatória do aluno. */
export interface TrailAssignmentInfo {
  /** AAAA-MM-DD ou null (sem prazo). */
  dueDate: string | null;
  status: AssignmentStatus;
}

export interface TrailCard {
  id: string;
  title: string;
  description: string | null;
  thumbnailUrl: string | null;
  courseCount: number;
  workloadHours: number;
  enrolled: boolean;
  progress: ProgressInfo;
  /** null = não é obrigatória. */
  assignment: TrailAssignmentInfo | null;
}

/** Onde retomar um curso: última aula vista, concluída ou não. */
export interface ResumePoint {
  lessonId: string;
  lessonTitle: string;
  /** false = nenhuma aula aberta ainda (a aula é a primeira do curso). */
  started: boolean;
  lessonCompleted: boolean;
  /** Segundo em que o vídeo parou; 0 = do início. */
  positionSeconds: number;
  /** Próxima pendente, só quando a última aula vista já foi concluída. */
  nextLessonId: string | null;
  nextLessonTitle: string | null;
}

export interface ContinueLearning {
  courseId: string;
  courseTitle: string;
  thumbnailUrl: string | null;
  resume: ResumePoint;
  progress: ProgressInfo;
}

export interface LearningHome {
  continueLearning: ContinueLearning | null;
  myTrails: TrailCard[];
  myCourses: CourseCard[];
  availableTrails: TrailCard[];
  availableCourses: CourseCard[];
}

export interface OutlineLesson {
  id: string;
  title: string;
  hasVideo: boolean;
  completed: boolean;
}

export interface OutlineModule {
  id: string;
  title: string;
  lessons: OutlineLesson[];
}

export interface StudentCourse {
  id: string;
  title: string;
  description: string | null;
  thumbnailUrl: string | null;
  workloadHours: number | null;
  instructorName: string;
  enrolled: boolean;
  progress: ProgressInfo;
  /** null = curso sem aulas. */
  resume: ResumePoint | null;
  modules: OutlineModule[];
  /** Faltam pré-requisitos: matrícula e aulas bloqueadas. */
  locked: boolean;
  missingPrerequisites: CourseRef[];
  /** null = curso sem avaliação ativa. */
  quiz: QuizStatus | null;
}

export interface LessonPlayer {
  id: string;
  title: string;
  description: string | null;
  videoId: string | null;
  materials: Material[];
  completed: boolean;
  lastPositionSeconds: number;
  courseId: string;
  courseTitle: string;
  moduleTitle: string;
  previousLessonId: string | null;
  nextLessonId: string | null;
}

export interface Completion {
  completed: boolean;
  courseProgress: ProgressInfo;
  nextLessonId: string | null;
  certificateIssued: boolean;
  /** Falta ser aprovado na avaliação do curso. */
  quizPending: boolean;
}

export interface StudentTrail {
  id: string;
  title: string;
  description: string | null;
  thumbnailUrl: string | null;
  workloadHours: number;
  enrolled: boolean;
  progress: ProgressInfo;
  /** null = não é obrigatória. */
  assignment: TrailAssignmentInfo | null;
  courses: CourseCard[];
}
