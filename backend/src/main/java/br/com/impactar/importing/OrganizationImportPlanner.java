package br.com.impactar.importing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import br.com.impactar.importing.dto.ImportRowResult;
import br.com.impactar.importing.dto.ImportStatus;

/**
 * Regras da importação de estrutura (diretoria;escola), sem acesso a banco.
 * Comparação de nomes sem diferenciar maiúsculas e espaços repetidos (Names.key).
 * Nome que já existe não é renomeado: a linha fica como UNCHANGED.
 */
public final class OrganizationImportPlanner {

    public static final String DIRECTORATE = "diretoria";
    public static final String SCHOOL = "escola";
    public static final List<String> COLUMNS = List.of(DIRECTORATE, SCHOOL);

    static final int MAX_DIRECTORATE = 150;
    static final int MAX_SCHOOL = 200;

    public record NewSchool(String directorateName, String schoolName) {
    }

    /**
     * @param newDirectorates nomes (já limpos) a criar
     * @param newSchools      escolas a criar; a diretoria pode ser nova ou existente
     */
    public record Plan(List<ImportRowResult> rows, List<String> newDirectorates, List<NewSchool> newSchools) {
    }

    private OrganizationImportPlanner() {
    }

    /**
     * @param existingDirectorates chaves (Names.key) das diretorias já cadastradas
     * @param existingSchools      chaves (Names.schoolKey) das escolas já cadastradas
     */
    public static Plan plan(CsvTable table, Set<String> existingDirectorates, Set<String> existingSchools) {
        List<ImportRowResult> rows = new ArrayList<>();
        Map<String, String> newDirectorates = new LinkedHashMap<>();   // chave -> nome
        Map<String, NewSchool> newSchools = new LinkedHashMap<>();
        Map<String, Integer> seen = new HashMap<>();                   // linha já vista (diretoria+escola)

        for (CsvTable.Row row : table.rows()) {
            String directorate = Names.clean(row.get(DIRECTORATE));
            String school = Names.clean(row.get(SCHOOL));
            Map<String, String> values = new LinkedHashMap<>();
            values.put(DIRECTORATE, directorate);
            values.put(SCHOOL, school);

            String error = validate(directorate, school);
            String pairKey = Names.schoolKey(directorate, school);
            if (error == null && seen.containsKey(pairKey)) {
                error = "Linha repetida (igual à linha " + seen.get(pairKey) + ").";
            }
            if (error != null) {
                rows.add(new ImportRowResult(row.line(), ImportStatus.ERROR, error, values));
                continue;
            }
            seen.put(pairKey, row.line());

            String directorateKey = Names.key(directorate);
            boolean directorateIsNew = !existingDirectorates.contains(directorateKey);
            if (directorateIsNew) {
                newDirectorates.putIfAbsent(directorateKey, directorate);
            }

            if (school.isEmpty()) {
                rows.add(directorateIsNew
                        ? new ImportRowResult(row.line(), ImportStatus.NEW, "Nova diretoria.", values)
                        : new ImportRowResult(row.line(), ImportStatus.UNCHANGED, "Diretoria já cadastrada.", values));
                continue;
            }

            if (existingSchools.contains(pairKey)) {
                rows.add(new ImportRowResult(row.line(), ImportStatus.UNCHANGED, "Escola já cadastrada.", values));
            } else {
                // Diretoria escrita como na primeira linha em que apareceu (o serviço busca pela chave)
                newSchools.put(pairKey, new NewSchool(newDirectorates.getOrDefault(directorateKey, directorate), school));
                rows.add(new ImportRowResult(row.line(), ImportStatus.NEW,
                        directorateIsNew ? "Nova diretoria e nova escola." : "Nova escola.", values));
            }
        }
        return new Plan(List.copyOf(rows), List.copyOf(newDirectorates.values()), List.copyOf(newSchools.values()));
    }

    private static String validate(String directorate, String school) {
        if (directorate.isEmpty()) {
            return "Informe a diretoria.";
        }
        if (directorate.length() > MAX_DIRECTORATE) {
            return "Nome da diretoria com mais de " + MAX_DIRECTORATE + " caracteres.";
        }
        if (school.length() > MAX_SCHOOL) {
            return "Nome da escola com mais de " + MAX_SCHOOL + " caracteres.";
        }
        return null;
    }
}
