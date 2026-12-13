export type Role = "ADMIN" | "INSTRUCTOR" | "STUDENT";

export interface Me {
  id: string;
  name: string;
  email: string;
  role: Role;
  mustChangePassword: boolean;
  /** null enquanto o usuário não estiver vinculado a uma escola. */
  schoolName: string | null;
  directorateName: string | null;
  /** Versão vigente do termo de uso e privacidade. */
  termsVersion: string;
  /** false = precisa aceitar o termo vigente antes de usar a plataforma. */
  termsAccepted: boolean;
}

/** Claims do JWT emitido pelo backend. */
export interface SessionPayload {
  sub: string;
  role: Role;
  name: string;
  mcp: boolean;
  /** Termo de uso vigente ainda não aceito. */
  tc: boolean;
  exp: number;
}
