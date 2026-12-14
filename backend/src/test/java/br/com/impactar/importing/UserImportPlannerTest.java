package br.com.impactar.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import br.com.impactar.importing.dto.ImportRowResult;
import br.com.impactar.importing.dto.ImportStatus;
import br.com.impactar.user.Role;

import org.junit.jupiter.api.Test;

class UserImportPlannerTest {

    private static final String HEADER = "nome;email;id_funcional;diretoria;escola\n";
    private static final UUID SCHOOL_A = UUID.randomUUID();
    private static final UUID SCHOOL_B = UUID.randomUUID();

    private static UserImportPlanner.Existing existing(Map<String, UserImportPlanner.ExistingUser> users,
                                                       Map<String, String> functionalIdOwners) {
        return new UserImportPlanner.Existing(users, functionalIdOwners,
                Set.of(Names.key("Norte 1")),
                Map.of(Names.schoolKey("Norte 1", "EE A"), SCHOOL_A, Names.schoolKey("Norte 1", "EE B"), SCHOOL_B));
    }

    private static UserImportPlanner.Plan plan(String rows, UserImportPlanner.Existing existing) {
        CsvTable table = CsvReader.read((HEADER + rows).getBytes(StandardCharsets.UTF_8), UserImportPlanner.COLUMNS);
        return UserImportPlanner.plan(table, existing);
    }

    private static UserImportPlanner.Plan plan(String rows) {
        return plan(rows, existing(Map.of(), Map.of()));
    }

    private static ImportRowResult only(UserImportPlanner.Plan plan) {
        assertEquals(1, plan.rows().size());
        return plan.rows().get(0);
    }

    @Test
    void newUserWithSchoolAndDefaultRole() {
        UserImportPlanner.Plan plan = plan("  Maria  da Silva ; Maria@SP.gov.br ;12345-6;norte 1;ee a\n");

        assertEquals(ImportStatus.NEW, only(plan).status());
        UserImportPlanner.NewUser user = plan.newUsers().get(0);
        assertEquals("Maria da Silva", user.name());
        assertEquals("maria@sp.gov.br", user.email());
        assertEquals("12345-6", user.functionalId());
        assertEquals(Role.STUDENT, user.role());
        assertEquals(SCHOOL_A, user.schoolId());
    }

    @Test
    void emptyOptionalFields() {
        UserImportPlanner.Plan plan = plan("João Lima;joao@sp.gov.br;;;\n");

        assertEquals(ImportStatus.NEW, only(plan).status());
        assertEquals(Role.STUDENT, plan.newUsers().get(0).role());
        assertNull(plan.newUsers().get(0).functionalId());
        assertNull(plan.newUsers().get(0).schoolId());
    }

    @Test
    void fieldValidations() {
        assertEquals(ImportStatus.ERROR, only(plan("Jo;jo@sp.gov.br;;;\n")).status());
        assertEquals(ImportStatus.ERROR, only(plan("Joana;sem-arroba;;;\n")).status());
        assertEquals(ImportStatus.ERROR, only(plan("Joana;;;;\n")).status());
        assertEquals(ImportStatus.ERROR, only(plan("Joana;j@sp.gov.br;1,23E+08;;\n")).status());
        assertEquals(ImportStatus.ERROR, only(plan("Joana;j@sp.gov.br;" + "1".repeat(31) + ";;\n")).status());
    }

    /** Segurança: a planilha nunca cria INSTRUTOR ou ADMIN, mesmo com uma coluna "perfil" no arquivo. */
    @Test
    void roleColumnIsIgnoredAndEveryNewUserIsStudent() {
        CsvTable table = CsvReader.read("""
                nome;email;id_funcional;perfil;diretoria;escola
                Ana Souza;ana@sp.gov.br;;ADMIN;;
                Bia Lima;bia@sp.gov.br;;INSTRUTOR;;
                """.getBytes(StandardCharsets.UTF_8), UserImportPlanner.COLUMNS);

        UserImportPlanner.Plan plan = UserImportPlanner.plan(table, existing(Map.of(), Map.of()));

        assertEquals(2, plan.newUsers().size());
        assertTrue(plan.newUsers().stream().allMatch(user -> user.role() == Role.STUDENT));
        assertTrue(plan.rows().stream().noneMatch(row -> row.values().containsKey("perfil")));
    }

    @Test
    void schoolValidations() {
        assertEquals(ImportStatus.ERROR, only(plan("Joana;j@sp.gov.br;;Norte 1;\n")).status());
        assertEquals(ImportStatus.ERROR, only(plan("Joana;j@sp.gov.br;;;EE A\n")).status());
        assertTrue(only(plan("Joana;j@sp.gov.br;;Sul;EE A\n")).message().contains("Diretoria não cadastrada"));
        assertTrue(only(plan("Joana;j@sp.gov.br;;Norte 1;EE Z\n")).message().contains("Escola não encontrada"));
    }

    @Test
    void duplicatesInFile() {
        UserImportPlanner.Plan plan = plan("""
                Ana Souza;ana@sp.gov.br;111;;
                Ana Outra;ANA@sp.gov.br;222;;
                Bia Lima;bia@sp.gov.br;111;;
                """);

        assertEquals(ImportStatus.NEW, plan.rows().get(0).status());
        assertTrue(plan.rows().get(1).message().contains("E-mail repetido"));
        assertTrue(plan.rows().get(2).message().contains("ID funcional repetido"));
        assertEquals(1, plan.newUsers().size());
    }

    @Test
    void functionalIdOfAnotherUserIsRejected() {
        UserImportPlanner.Plan plan = plan("Ana Souza;ana@sp.gov.br;111;;\n",
                existing(Map.of(), Map.of("111", "outra@sp.gov.br")));

        assertTrue(only(plan).message().contains("outro usuário"));
    }

    @Test
    void existingEmailUpdatesOnlySchoolAndFunctionalId() {
        UUID id = UUID.randomUUID();
        UserImportPlanner.Existing existing = existing(
                Map.of("ana@sp.gov.br", new UserImportPlanner.ExistingUser(id, "ana@sp.gov.br", "111", SCHOOL_A)),
                Map.of("111", "ana@sp.gov.br"));

        UserImportPlanner.Plan plan = plan("Outro Nome;ana@sp.gov.br;222;Norte 1;EE B\n", existing);

        assertEquals(ImportStatus.UPDATE, only(plan).status());
        assertTrue(plan.newUsers().isEmpty());
        assertEquals(new UserImportPlanner.UserChange(id, "222", SCHOOL_B), plan.changes().get(0));
    }

    @Test
    void reimportingSameDataIsUnchangedAndEmptyColumnsKeepValues() {
        UUID id = UUID.randomUUID();
        UserImportPlanner.Existing existing = existing(
                Map.of("ana@sp.gov.br", new UserImportPlanner.ExistingUser(id, "ana@sp.gov.br", "111", SCHOOL_A)),
                Map.of("111", "ana@sp.gov.br"));

        assertEquals(ImportStatus.UNCHANGED, only(plan("Ana Souza;ana@sp.gov.br;111;Norte 1;EE A\n", existing)).status());
        assertEquals(ImportStatus.UNCHANGED, only(plan("Ana Souza;ana@sp.gov.br;;;\n", existing)).status());
    }

    @Test
    void onlySchoolChanges() {
        UUID id = UUID.randomUUID();
        UserImportPlanner.Existing existing = existing(
                Map.of("ana@sp.gov.br", new UserImportPlanner.ExistingUser(id, "ana@sp.gov.br", null, null)),
                Map.of());

        UserImportPlanner.Plan plan = plan("Ana Souza;ana@sp.gov.br;;Norte 1;EE A\n", existing);

        assertEquals(new UserImportPlanner.UserChange(id, null, SCHOOL_A), plan.changes().get(0));
    }
}
