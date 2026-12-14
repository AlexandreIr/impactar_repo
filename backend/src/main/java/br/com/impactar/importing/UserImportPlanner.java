package br.com.impactar.importing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import br.com.impactar.importing.dto.ImportRowResult;
import br.com.impactar.importing.dto.ImportStatus;
import br.com.impactar.user.Role;

/**
 * Regras da importação de usuários (nome;email;id_funcional;perfil;diretoria;escola), sem acesso a banco.
 *
 * E-mail já cadastrado (D4): altera só escola e ID funcional; nome, perfil e senha não mudam e nenhum
 * e-mail é enviado. Coluna vazia não apaga o que já existe.
 */
public final class UserImportPlanner {

    public static final String NAME = "nome";
    public static final String EMAIL = "email";
    public static final String FUNCTIONAL_ID = "id_funcional";
    public static final String ROLE = "perfil";
    public static final String DIRECTORATE = "diretoria";
    public static final String SCHOOL = "escola";
    public static final List<String> COLUMNS = List.of(NAME, EMAIL, FUNCTIONAL_ID, ROLE, DIRECTORATE, SCHOOL);

    static final int MIN_NAME = 3;
    static final int MAX_NAME = 150;
    static final int MAX_EMAIL = 255;
    static final int MAX_FUNCTIONAL_ID = 30;

    /** Formato simples: algo@algo.dominio, sem espaços. */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    /** Letras, números, ponto, barra e hífen. Pega a notação científica do Excel (ex.: 1,23E+08). */
    private static final Pattern FUNCTIONAL_ID_PATTERN = Pattern.compile("^[0-9A-Za-z./-]+$");

    private static final Map<String, Role> ROLES = Map.of(
            "ALUNO", Role.STUDENT,
            "INSTRUTOR", Role.INSTRUCTOR,
            "ADMIN", Role.ADMIN);

    /** Snapshot do usuário já cadastrado (o serviço carrega pelos e-mails do arquivo). */
    public record ExistingUser(UUID id, String email, String functionalId, UUID schoolId) {
    }

    public record NewUser(String name, String email, Role role, String functionalId, UUID schoolId) {
    }

    /** null = manter o valor atual. */
    public record UserChange(UUID userId, String functionalId, UUID schoolId) {
    }

    public record Plan(List<ImportRowResult> rows, List<NewUser> newUsers, List<UserChange> changes) {
    }

    /**
     * Dados já cadastrados que a validação precisa.
     *
     * @param usersByEmail          usuários existentes cujo e-mail aparece no arquivo
     * @param functionalIdOwners    ID funcional -> e-mail do dono, para os IDs que aparecem no arquivo
     * @param directorates          chaves (Names.key) das diretorias cadastradas
     * @param schools               Names.schoolKey -> id da escola
     */
    public record Existing(Map<String, ExistingUser> usersByEmail,
                           Map<String, String> functionalIdOwners,
                           Set<String> directorates,
                           Map<String, UUID> schools) {
    }

    private UserImportPlanner() {
    }

    public static Plan plan(CsvTable table, Existing existing) {
        List<ImportRowResult> rows = new ArrayList<>();
        List<NewUser> newUsers = new ArrayList<>();
        List<UserChange> changes = new ArrayList<>();
        Map<String, Integer> emailsSeen = new HashMap<>();
        Map<String, Integer> functionalIdsSeen = new HashMap<>();

        for (CsvTable.Row row : table.rows()) {
            String name = Names.clean(row.get(NAME));
            String email = row.get(EMAIL).trim().toLowerCase(Locale.ROOT);   // mesma regra de User.normalizeEmail
            String functionalId = Names.clean(row.get(FUNCTIONAL_ID));
            String roleText = Names.clean(row.get(ROLE)).toUpperCase(Locale.ROOT);
            String directorate = Names.clean(row.get(DIRECTORATE));
            String school = Names.clean(row.get(SCHOOL));

            Map<String, String> values = new LinkedHashMap<>();
            values.put(NAME, name);
            values.put(EMAIL, email);
            values.put(FUNCTIONAL_ID, functionalId);
            values.put(ROLE, roleText.isEmpty() ? "ALUNO" : roleText);
            values.put(DIRECTORATE, directorate);
            values.put(SCHOOL, school);

            String error = validateFields(name, email, functionalId, roleText);
            UUID schoolId = null;
            if (error == null) {
                SchoolLookup lookup = lookupSchool(directorate, school, existing);
                error = lookup.error();
                schoolId = lookup.schoolId();
            }
            if (error == null && emailsSeen.containsKey(email)) {
                error = "E-mail repetido no arquivo (linha " + emailsSeen.get(email) + ").";
            }
            if (error == null && !functionalId.isEmpty() && functionalIdsSeen.containsKey(functionalId)) {
                error = "ID funcional repetido no arquivo (linha " + functionalIdsSeen.get(functionalId) + ").";
            }
            if (error == null && !functionalId.isEmpty()) {
                String owner = existing.functionalIdOwners().get(functionalId);
                if (owner != null && !owner.equals(email)) {
                    error = "ID funcional já pertence a outro usuário.";
                }
            }

            if (error != null) {
                rows.add(new ImportRowResult(row.line(), ImportStatus.ERROR, error, values));
                continue;
            }
            emailsSeen.put(email, row.line());
            if (!functionalId.isEmpty()) {
                functionalIdsSeen.put(functionalId, row.line());
            }

            ExistingUser current = existing.usersByEmail().get(email);
            if (current == null) {
                Role role = roleText.isEmpty() ? Role.STUDENT : ROLES.get(roleText);
                newUsers.add(new NewUser(name, email, role, functionalId.isEmpty() ? null : functionalId, schoolId));
                rows.add(new ImportRowResult(row.line(), ImportStatus.NEW, "Novo usuário: recebe o e-mail de acesso.", values));
                continue;
            }

            boolean functionalIdChanges = !functionalId.isEmpty() && !functionalId.equals(current.functionalId());
            boolean schoolChanges = schoolId != null && !Objects.equals(schoolId, current.schoolId());
            if (!functionalIdChanges && !schoolChanges) {
                rows.add(new ImportRowResult(row.line(), ImportStatus.UNCHANGED, "Já cadastrado, sem alterações.", values));
                continue;
            }
            changes.add(new UserChange(current.id(),
                    functionalIdChanges ? functionalId : null,
                    schoolChanges ? schoolId : null));
            rows.add(new ImportRowResult(row.line(), ImportStatus.UPDATE, updateMessage(functionalIdChanges, schoolChanges), values));
        }
        return new Plan(List.copyOf(rows), List.copyOf(newUsers), List.copyOf(changes));
    }

    private static String validateFields(String name, String email, String functionalId, String roleText) {
        if (name.length() < MIN_NAME || name.length() > MAX_NAME) {
            return "Nome deve ter entre " + MIN_NAME + " e " + MAX_NAME + " caracteres.";
        }
        if (email.isEmpty()) {
            return "Informe o e-mail.";
        }
        if (email.length() > MAX_EMAIL || !EMAIL_PATTERN.matcher(email).matches()) {
            return "E-mail inválido.";
        }
        if (functionalId.length() > MAX_FUNCTIONAL_ID) {
            return "ID funcional com mais de " + MAX_FUNCTIONAL_ID + " caracteres.";
        }
        if (!functionalId.isEmpty() && !FUNCTIONAL_ID_PATTERN.matcher(functionalId).matches()) {
            return "ID funcional inválido (no Excel, formate a coluna como Texto).";
        }
        if (!roleText.isEmpty() && !ROLES.containsKey(roleText)) {
            return "Perfil inválido: use ALUNO, INSTRUTOR ou ADMIN.";
        }
        return null;
    }

    private record SchoolLookup(UUID schoolId, String error) {
    }

    private static SchoolLookup lookupSchool(String directorate, String school, Existing existing) {
        if (directorate.isEmpty() && school.isEmpty()) {
            return new SchoolLookup(null, null);
        }
        if (school.isEmpty()) {
            return new SchoolLookup(null, "Informe a escola (ou deixe diretoria e escola vazias).");
        }
        if (directorate.isEmpty()) {
            return new SchoolLookup(null, "Informe a diretoria da escola.");
        }
        if (!existing.directorates().contains(Names.key(directorate))) {
            return new SchoolLookup(null, "Diretoria não cadastrada. Importe a estrutura antes.");
        }
        UUID schoolId = existing.schools().get(Names.schoolKey(directorate, school));
        return schoolId == null
                ? new SchoolLookup(null, "Escola não encontrada nesta diretoria. Importe a estrutura antes.")
                : new SchoolLookup(schoolId, null);
    }

    private static String updateMessage(boolean functionalIdChanges, boolean schoolChanges) {
        if (functionalIdChanges && schoolChanges) {
            return "Já cadastrado: atualiza escola e ID funcional.";
        }
        return functionalIdChanges ? "Já cadastrado: atualiza o ID funcional." : "Já cadastrado: atualiza a escola.";
    }
}
