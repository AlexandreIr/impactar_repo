package br.com.impactar.audit;

import java.util.Arrays;
import java.util.List;

/**
 * Ações registradas. O nome vai para o banco: renomear exige migration.
 * Regra: tudo que admin ou instrutor altera, menos reordenar módulos e aulas, e a exportação de dados.
 */
public enum AuditAction {

    USER_CREATED(AuditCategory.USERS, "Usuário criado"),
    USER_UPDATED(AuditCategory.USERS, "Usuário alterado"),
    USER_ACCESS_RESET(AuditCategory.USERS, "Acesso reenviado"),
    USER_ANONYMIZED(AuditCategory.USERS, "Dados anonimizados (LGPD)"),
    USERS_IMPORTED(AuditCategory.USERS, "Usuários importados"),
    ORGANIZATION_IMPORTED(AuditCategory.USERS, "Diretorias e escolas importadas"),

    INVITE_CREATED(AuditCategory.INVITES, "Convite criado"),
    INVITE_REVOKED(AuditCategory.INVITES, "Convite revogado"),

    COURSE_CREATED(AuditCategory.CONTENT, "Curso criado"),
    COURSE_UPDATED(AuditCategory.CONTENT, "Curso alterado"),
    COURSE_PUBLISHED(AuditCategory.CONTENT, "Curso publicado"),
    COURSE_UNPUBLISHED(AuditCategory.CONTENT, "Curso despublicado"),
    COURSE_DELETED(AuditCategory.CONTENT, "Curso excluído"),
    COURSE_PREREQUISITES_CHANGED(AuditCategory.CONTENT, "Pré-requisitos alterados"),
    QUIZ_CHANGED(AuditCategory.CONTENT, "Avaliação alterada"),
    MODULE_CREATED(AuditCategory.CONTENT, "Módulo criado"),
    MODULE_RENAMED(AuditCategory.CONTENT, "Módulo renomeado"),
    MODULE_DELETED(AuditCategory.CONTENT, "Módulo excluído"),
    LESSON_CREATED(AuditCategory.CONTENT, "Aula criada"),
    LESSON_UPDATED(AuditCategory.CONTENT, "Aula alterada"),
    LESSON_DELETED(AuditCategory.CONTENT, "Aula excluída"),
    MATERIAL_ADDED(AuditCategory.CONTENT, "Material adicionado"),
    MATERIAL_DELETED(AuditCategory.CONTENT, "Material excluído"),

    TRAIL_CREATED(AuditCategory.TRAILS, "Trilha criada"),
    TRAIL_UPDATED(AuditCategory.TRAILS, "Trilha alterada"),
    TRAIL_COURSES_CHANGED(AuditCategory.TRAILS, "Cursos da trilha alterados"),
    TRAIL_PUBLISHED(AuditCategory.TRAILS, "Trilha publicada"),
    TRAIL_UNPUBLISHED(AuditCategory.TRAILS, "Trilha despublicada"),
    TRAIL_DELETED(AuditCategory.TRAILS, "Trilha excluída"),
    TRAIL_ASSIGNED(AuditCategory.TRAILS, "Trilha atribuída"),
    TRAIL_UNASSIGNED(AuditCategory.TRAILS, "Atribuição removida"),

    PROGRESS_EXPORTED(AuditCategory.EXPORTS, "Progresso exportado (CSV)");

    private final AuditCategory category;
    private final String label;

    AuditAction(AuditCategory category, String label) {
        this.category = category;
        this.label = label;
    }

    public String label() {
        return label;
    }

    static List<String> namesOf(AuditCategory category) {
        return Arrays.stream(values())
                .filter(action -> action.category == category)
                .map(Enum::name)
                .toList();
    }
}
