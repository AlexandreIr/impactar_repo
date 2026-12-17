package br.com.impactar.importing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.importing.dto.ImportPreview;
import br.com.impactar.importing.dto.ImportSummary;
import br.com.impactar.importing.dto.OrganizationImportResult;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.RegionalDirectorateRepository;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Importação de diretorias e escolas (S2-02). Sem estado: o confirm valida o arquivo de novo. */
@Service
public class OrganizationImportService {

    private static final Logger log = LoggerFactory.getLogger(OrganizationImportService.class);

    private final RegionalDirectorateRepository directorateRepository;
    private final SchoolRepository schoolRepository;
    private final AuditLog auditLog;

    public OrganizationImportService(RegionalDirectorateRepository directorateRepository,
                                     SchoolRepository schoolRepository,
                                     AuditLog auditLog) {
        this.directorateRepository = directorateRepository;
        this.schoolRepository = schoolRepository;
        this.auditLog = auditLog;
    }

    public static byte[] template() {
        return CsvReader.template(OrganizationImportPlanner.COLUMNS,
                List.of("Diretoria de Ensino - Região Exemplo", "EE Escola Exemplo"));
    }

    @Transactional(readOnly = true)
    public ImportPreview preview(byte[] file) {
        CsvTable table = CsvReader.read(file, OrganizationImportPlanner.COLUMNS);
        OrganizationImportPlanner.Plan plan = plan(table, directorateRepository.findAll());
        ImportSummary summary = ImportSummary.of(plan.rows());
        log.info("Importação de estrutura (prévia): {} linha(s), {} nova(s), {} erro(s)",
                summary.total(), summary.created(), summary.errors());
        return new ImportPreview(table.columns(), plan.rows(), summary);
    }

    /** Tudo ou nada: com qualquer linha em erro, nada é gravado (422). */
    @Transactional
    public OrganizationImportResult confirm(byte[] file) {
        CsvTable table = CsvReader.read(file, OrganizationImportPlanner.COLUMNS);
        List<RegionalDirectorate> directorates = directorateRepository.findAll();
        OrganizationImportPlanner.Plan plan = plan(table, directorates);
        ImportErrors.rejectIfAny(ImportSummary.of(plan.rows()));

        Map<String, RegionalDirectorate> byKey = new HashMap<>();
        directorates.forEach(directorate -> byKey.put(Names.key(directorate.getName()), directorate));
        for (String name : plan.newDirectorates()) {
            byKey.put(Names.key(name), directorateRepository.save(new RegionalDirectorate(name)));
        }

        List<School> schools = plan.newSchools().stream()
                .map(school -> new School(byKey.get(Names.key(school.directorateName())), school.schoolName()))
                .toList();
        schoolRepository.saveAll(schools);

        log.info("Importação de estrutura confirmada: {} diretoria(s) e {} escola(s) criadas",
                plan.newDirectorates().size(), schools.size());
        if (plan.newDirectorates().size() + schools.size() > 0) {
            auditLog.record(AuditAction.ORGANIZATION_IMPORTED, null, null,
                    plan.newDirectorates().size() + " diretoria(s) e " + schools.size() + " escola(s) criadas");
        }
        return new OrganizationImportResult(plan.newDirectorates().size(), schools.size());
    }

    private OrganizationImportPlanner.Plan plan(CsvTable table, List<RegionalDirectorate> directorates) {
        Set<String> directorateKeys = directorates.stream()
                .map(directorate -> Names.key(directorate.getName()))
                .collect(Collectors.toSet());
        Set<String> schoolKeys = schoolRepository.findAllRefs().stream()
                .map(school -> Names.schoolKey(school.directorateName(), school.name()))
                .collect(Collectors.toSet());
        return OrganizationImportPlanner.plan(table, directorateKeys, schoolKeys);
    }
}
