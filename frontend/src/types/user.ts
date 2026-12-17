import type { Role } from "@/types/auth";

export interface UserSummary {
  id: string;
  name: string;
  email: string;
  role: Role;
  active: boolean;
  mustChangePassword: boolean;
  functionalId: string | null;
  schoolId: string | null;
  schoolName: string | null;
  directorateName: string | null;
  createdAt: string;
}

/** Escola para seleção no formulário (GET /admin/schools). */
export interface SchoolOption {
  id: string;
  name: string;
  directorateName: string;
}

export interface CreateUserInput {
  name: string;
  email: string;
  role: Role;
  functionalId: string | null;
  schoolId: string | null;
}

export interface UpdateUserInput {
  name: string;
  role: Role;
  active: boolean;
  /** null remove o valor atual. */
  functionalId: string | null;
  schoolId: string | null;
}

/** Diretoria de ensino (GET /admin/directorates). */
export interface DirectorateOption {
  id: string;
  name: string;
}
