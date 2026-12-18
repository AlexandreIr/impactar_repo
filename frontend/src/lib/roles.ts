import type { Role } from "@/types/auth";

export const ROLES: Role[] = ["STUDENT", "INSTRUCTOR", "ADMIN"];

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: "Administrador",
  INSTRUCTOR: "Instrutor",
  STUDENT: "Aluno",
};

export interface NavItem {
  href: string;
  label: string;
  /** Outros caminhos que marcam o item como ativo. */
  activeFor?: string[];
}

/** Telas da área do aluno: Cursos (com as trilhas), Anotações e Certificados. */
export const STUDENT_AREA_PATHS = ["/cursos", "/trilhas", "/anotacoes", "/certificados"];

/**
 * Menu do cabeçalho por perfil. Regra do projeto: nada entra aqui sem pedido expresso
 * (claude/regras-de-interface.md). O aluno não tem itens: navega pelas abas da área do aluno.
 */
export const NAV_BY_ROLE: Record<Role, NavItem[]> = {
  ADMIN: [
    { href: "/admin/painel", label: "Painel" },
    { href: "/admin/usuarios", label: "Usuários" },
    { href: "/admin/trilhas", label: "Trilhas" },
    { href: "/instrutor", label: "Cursos" },
    { href: "/cursos", label: "Área do aluno", activeFor: STUDENT_AREA_PATHS },
  ],
  INSTRUCTOR: [
    { href: "/instrutor", label: "Meus cursos" },
    { href: "/cursos", label: "Área do aluno", activeFor: STUDENT_AREA_PATHS },
  ],
  STUDENT: [],
};
