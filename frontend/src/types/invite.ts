export type InviteStatus = "ATIVO" | "ESGOTADO" | "EXPIRADO" | "REVOGADO";

export interface Invite {
  id: string;
  label: string;
  /** null = convite geral. */
  directorateName: string | null;
  allowedEmailDomain: string | null;
  /** null = sem limite. */
  maxUses: number | null;
  usedCount: number;
  /** null = permanente. */
  expiresAt: string | null;
  createdAt: string;
  status: InviteStatus;
}

/** O link só vem na criação. */
export interface CreatedInvite {
  invite: Invite;
  link: string;
}

export interface InviteInput {
  label: string;
  directorateId: string | null;
  /** Último dia de validade (AAAA-MM-DD). */
  validUntil: string | null;
  maxUses: number | null;
  allowedEmailDomain: string | null;
}

/** Dados do convite na página pública de cadastro. */
export interface PublicInvite {
  directorateName: string | null;
  allowedEmailDomain: string | null;
}

export interface SignupInput {
  name: string;
  email: string;
  functionalId: string | null;
  schoolId: string;
  password: string;
}

export interface SignupConfirmation {
  /** O ID funcional informado já era de outro usuário e não foi gravado. */
  functionalIdIgnored: boolean;
}
