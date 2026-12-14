package br.com.impactar.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import br.com.impactar.importing.dto.ImportStatus;

import org.junit.jupiter.api.Test;

class OrganizationImportPlannerTest {

    private static OrganizationImportPlanner.Plan plan(String csv, Set<String> directorates, Set<String> schools) {
        CsvTable table = CsvReader.read(("diretoria;escola\n" + csv).getBytes(StandardCharsets.UTF_8),
                OrganizationImportPlanner.COLUMNS);
        return OrganizationImportPlanner.plan(table, directorates, schools);
    }

    private static List<ImportStatus> statuses(OrganizationImportPlanner.Plan plan) {
        return plan.rows().stream().map(row -> row.status()).toList();
    }

    @Test
    void createsDirectorateOnceAndEachSchool() {
        OrganizationImportPlanner.Plan plan = plan("Norte 1;EE A\nNORTE  1;EE B\n", Set.of(), Set.of());

        assertEquals(List.of(ImportStatus.NEW, ImportStatus.NEW), statuses(plan));
        assertEquals(List.of("Norte 1"), plan.newDirectorates());
        assertEquals(2, plan.newSchools().size());
        assertEquals("Norte 1", plan.newSchools().get(1).directorateName());
    }

    @Test
    void existingNamesAreUnchangedIgnoringCaseAndSpaces() {
        OrganizationImportPlanner.Plan plan = plan(" norte 1 ;ee   a\nNorte 1;\n",
                Set.of(Names.key("Norte 1")), Set.of(Names.schoolKey("Norte 1", "EE A")));

        assertEquals(List.of(ImportStatus.UNCHANGED, ImportStatus.UNCHANGED), statuses(plan));
        assertTrue(plan.newDirectorates().isEmpty());
        assertTrue(plan.newSchools().isEmpty());
    }

    @Test
    void newSchoolInExistingDirectorate() {
        OrganizationImportPlanner.Plan plan = plan("Norte 1;EE Nova\n", Set.of(Names.key("Norte 1")), Set.of());

        assertEquals(List.of(ImportStatus.NEW), statuses(plan));
        assertTrue(plan.newDirectorates().isEmpty());
        assertEquals(1, plan.newSchools().size());
    }

    @Test
    void sameSchoolNameInDifferentDirectoratesIsAllowed() {
        OrganizationImportPlanner.Plan plan = plan("Norte;EE Centro\nSul;EE Centro\n", Set.of(), Set.of());

        assertEquals(List.of(ImportStatus.NEW, ImportStatus.NEW), statuses(plan));
        assertEquals(2, plan.newSchools().size());
    }

    @Test
    void errorsForMissingDirectorateTooLongNamesAndRepeatedLines() {
        OrganizationImportPlanner.Plan plan = plan(
                ";EE A\n" + "x".repeat(151) + ";EE B\nNorte;" + "y".repeat(201) + "\nNorte;EE C\nnorte;ee c\n",
                Set.of(), Set.of());

        assertEquals(List.of(ImportStatus.ERROR, ImportStatus.ERROR, ImportStatus.ERROR, ImportStatus.NEW, ImportStatus.ERROR),
                statuses(plan));
        assertTrue(plan.rows().get(4).message().contains("linha 5"));
    }
}
