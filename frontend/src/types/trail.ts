export interface TrailAdminSummary {
  id: string;
  title: string;
  thumbnailUrl: string | null;
  published: boolean;
  courseCount: number;
  updatedAt: string;
}

export interface TrailCourseItem {
  courseId: string;
  title: string;
  published: boolean;
  workloadHours: number | null;
  instructorName: string;
}

export interface TrailAdminDetail {
  id: string;
  title: string;
  description: string | null;
  thumbnailUrl: string | null;
  published: boolean;
  signerName: string | null;
  signerRole: string | null;
  courses: TrailCourseItem[];
}

export interface TrailInput {
  title: string;
  description: string;
  thumbnailUrl: string;
  signerName: string;
  signerRole: string;
}

export type AssignmentTarget = "DIRECTORATE" | "SCHOOL" | "USERS";
export type AssignmentStatus = "EM_DIA" | "ATRASADA" | "CONCLUIDA";

export interface AssignmentInput {
  target: AssignmentTarget;
  /** Diretorias, escolas ou usuários, conforme o target. */
  ids: string[];
  mandatory: boolean;
  /** AAAA-MM-DD; só para trilha obrigatória. */
  dueDate: string | null;
}

export interface AssignmentResult {
  newEnrollments: number;
  upgraded: number;
  alreadyMandatory: number;
  skipped: number;
}

/** Aluno com a trilha atribuída (aba "Atribuições"). */
export interface TrailAssignment {
  userId: string;
  name: string;
  email: string;
  schoolName: string | null;
  directorateName: string | null;
  mandatory: boolean;
  dueDate: string | null;
  assignedAt: string;
  percent: number;
  status: AssignmentStatus;
}
