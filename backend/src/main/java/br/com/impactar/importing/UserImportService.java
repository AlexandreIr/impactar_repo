package br.com.impactar.importing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.importing.dto.ImportPreview;
import br.com.impactar.importing.dto.ImportSummary;
import br.com.impactar.importing.dto.UserImportResult;
import br.com.impactar.notification.MailProperties;
import br.com.impactar.organization.RegionalDirectorateRepository;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.user.NewUserData;
import br.com.impactar.user.User;
import br.com.impactar.user.UserAdminService;
import br.com.impactar.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Importação de usuários (S2-02). Sem estado: o confirm valida o arquivo de novo e grava tudo
 * numa transação (usuários, alterações e e-mails na fila), ou nada.
 * Logs só com contagens: nenhum e-mail ou ID funcional.
 */
@Service
public class UserImportService {

    private static final Logger log = LoggerFactory.getLogger(UserImportService.class);

    private final UserRepository userRepository;
    private final RegionalDirectorateRepository directorateRepository;
    private final SchoolRepository schoolRepository;
    private final UserAdminService userAdminService;
    private final MailProperties mailProperties;
    private final AuditLog auditLog;

    public UserImportService(UserRepository userRepository,
                             RegionalDirectorateRepository directorateRepository,
                             SchoolRepository schoolRepository,
                             UserAdminService userAdminService,
                             MailProperties mailProperties,
                             AuditLog auditLog) {
        this.userRepository = userRepository;
        this.directorateRepository = directorateRepository;
        this.schoolRepository = schoolRepository;
        this.userAdminService = userAdminService;
        this.mailProperties = mailProperties;
        this.auditLog = auditLog;
    }

    public static byte[] template() {
        return CsvReader.template(UserImportPlanner.COLUMNS, List.of(
                "Maria da Silva", "maria.silva@professor.educacao.sp.gov.br", "1234567",
                "Diretoria de Ensino - Região Exemplo", "EE Escola Exemplo"));
    }

    @Transactional(readOnly = true)
    public ImportPreview preview(byte[] file) {
        CsvTable table = CsvReader.read(file, UserImportPlanner.COLUMNS);
        UserImportPlanner.Plan plan = UserImportPlanner.plan(table, load(table).existing());
        ImportSummary summary = ImportSummary.of(plan.rows());
        log.info("Importação de usuários (prévia): {} linha(s), {} nova(s), {} alteração(ões), {} erro(s)",
                summary.total(), summary.created(), summary.updated(), summary.errors());
        return new ImportPreview(table.columns(), plan.rows(), summary);
    }

    /** Tudo ou nada: com qualquer linha em erro, nada é gravado (422). */
    @Transactional
    public UserImportResult confirm(byte[] file) {
        CsvTable table = CsvReader.read(file, UserImportPlanner.COLUMNS);
        Loaded loaded = load(table);
        UserImportPlanner.Plan plan = UserImportPlanner.plan(table, loaded.existing());
        ImportErrors.rejectIfAny(ImportSummary.of(plan.rows()));

        for (UserImportPlanner.UserChange change : plan.changes()) {
            User user = loaded.usersById().get(change.userId());
            if (change.functionalId() != null) {
                user.setFunctionalId(change.functionalId());
            }
            if (change.schoolId() != null) {
                user.setSchool(schoolRepository.getReferenceById(change.schoolId()));
            }
        }

        List<NewUserData> drafts = plan.newUsers().stream()
                .map(user -> new NewUserData(user.name(), user.email(), user.role(), user.functionalId(),
                        user.schoolId() == null ? null : schoolRepository.getReferenceById(user.schoolId())))
                .toList();
        int created = userAdminService.createImported(drafts).size();

        int estimatedDays = estimatedDays(created);
        log.info("Importação de usuários confirmada: {} criado(s), {} atualizado(s), {} e-mail(s) na fila (~{} dia(s))",
                created, plan.changes().size(), created, estimatedDays);
        if (created + plan.changes().size() > 0) {
            auditLog.record(AuditAction.USERS_IMPORTED, null, null,
                    created + " criado(s), " + plan.changes().size() + " atualizado(s)");
        }
        return new UserImportResult(created, plan.changes().size(), created, estimatedDays);
    }

    /** Dias para enviar as boas-vindas, pelo teto diário de massa (ex.: 500 / 200 = 3). */
    int estimatedDays(int emails) {
        int perDay = Math.max(1, mailProperties.bulkDailyLimit());
        return (emails + perDay - 1) / perDay;
    }

    private record Loaded(UserImportPlanner.Existing existing, Map<UUID, User> usersById) {
    }

    /** Carrega só o que o arquivo cita: usuários pelos e-mails, donos dos IDs funcionais e a estrutura. */
    private Loaded load(CsvTable table) {
        Set<String> emails = table.rows().stream()
                .map(row -> User.normalizeEmail(row.get(UserImportPlanner.EMAIL)))
                .filter(email -> !email.isEmpty())
                .collect(Collectors.toSet());
        Set<String> functionalIds = table.rows().stream()
                .map(row -> Names.clean(row.get(UserImportPlanner.FUNCTIONAL_ID)))
                .filter(id -> !id.isEmpty())
                .collect(Collectors.toSet());

        Map<String, UserImportPlanner.ExistingUser> usersByEmail = new HashMap<>();
        Map<UUID, User> usersById = new HashMap<>();
        if (!emails.isEmpty()) {
            for (User user : userRepository.findByEmailIn(emails)) {
                UUID schoolId = user.getSchool() == null ? null : user.getSchool().getId();
                usersByEmail.put(user.getEmail(),
                        new UserImportPlanner.ExistingUser(user.getId(), user.getEmail(), user.getFunctionalId(), schoolId));
                usersById.put(user.getId(), user);
            }
        }

        Map<String, String> functionalIdOwners = new HashMap<>();
        if (!functionalIds.isEmpty()) {
            userRepository.findByFunctionalIdIn(functionalIds)
                    .forEach(user -> functionalIdOwners.put(user.getFunctionalId(), user.getEmail()));
        }

        Set<String> directorates = directorateRepository.findAll().stream()
                .map(directorate -> Names.key(directorate.getName()))
                .collect(Collectors.toSet());
        Map<String, UUID> schools = new HashMap<>();
        schoolRepository.findAllRefs()
                .forEach(school -> schools.put(Names.schoolKey(school.directorateName(), school.name()), school.id()));

        return new Loaded(new UserImportPlanner.Existing(usersByEmail, functionalIdOwners, directorates, schools), usersById);
    }
}
