import type { Role } from "@/types/auth";

export type AuditCategory = "USERS" | "INVITES" | "CONTENT" | "TRAILS" | "EXPORTS";

/** Registro de auditoria. Os nomes são os atuais: null = usuário excluído. */
export interface AuditEntry {
  id: number;
  createdAt: string;
  actorName: string | null;
  /** Perfil no momento da ação. */
  actorRole: Role;
  /** Já em português: "Curso publicado". */
  action: string;
  /** Título do item na época; null = ação sobre usuário, importação ou exportação. */
  targetLabel: string | null;
  hasTargetUser: boolean;
  targetUserName: string | null;
  details: string | null;
}

export interface AuditFilter {
  category: AuditCategory | "";
  search: string;
  /** AAAA-MM-DD ou vazio; os dois dias entram. */
  from: string;
  to: string;
}
