package br.com.impactar.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import br.com.impactar.audit.AuditLog;
import br.com.impactar.importing.dto.UserImportResult;
import br.com.impactar.notification.MailProperties;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.RegionalDirectorateRepository;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRef;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.NewUserData;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserAdminService;
import br.com.impactar.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class UserImportServiceTest {

    private static final String HEADER = "nome;email;id_funcional;diretoria;escola\n";
    private static final UUID SCHOOL_ID = UUID.randomUUID();

    private final UserRepository userRepository = mock(UserRepository.class);
    private final RegionalDirectorateRepository directorateRepository = mock(RegionalDirectorateRepository.class);
    private final SchoolRepository schoolRepository = mock(SchoolRepository.class);
    private final UserAdminService userAdminService = mock(UserAdminService.class);
    private final MailProperties mailProperties = mock(MailProperties.class);
    private final UserImportService service = new UserImportService(
            userRepository, directorateRepository, schoolRepository, userAdminService, mailProperties,
            mock(AuditLog.class));

    private final School school = mock(School.class);

    @BeforeEach
    void setUp() {
        when(mailProperties.bulkDailyLimit()).thenReturn(200);
        when(directorateRepository.findAll()).thenReturn(List.of(new RegionalDirectorate("Norte 1")));
        when(schoolRepository.findAllRefs()).thenReturn(List.of(new SchoolRef(SCHOOL_ID, "Norte 1", "EE A")));
        when(schoolRepository.getReferenceById(SCHOOL_ID)).thenReturn(school);
        when(userRepository.findByEmailIn(anyCollection())).thenReturn(List.of());
        when(userRepository.findByFunctionalIdIn(anyCollection())).thenReturn(List.of());
        when(userAdminService.createImported(anyList())).thenAnswer(inv -> {
            List<NewUserData> drafts = inv.getArgument(0);
            return drafts.stream().map(d -> new User(d.name(), d.email(), "hash", d.role())).toList();
        });
    }

    private static byte[] csv(String rows) {
        return (HEADER + rows).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void anyErrorRejectsTheWholeFile() {
        ApiException ex = assertThrows(ApiException.class, () -> service.confirm(csv("""
                Ana Souza;ana@sp.gov.br;111;Norte 1;EE A
                Bia Lima;email-invalido;;;
                """)));

        assertEquals(422, ex.getStatus().value());
        verify(userAdminService, never()).createImported(any());
    }

    @Test
    void confirmCreatesNewUsersAndUpdatesExistingOnes() {
        User existing = new User("Carla Dias", "carla@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        when(userRepository.findByEmailIn(anyCollection())).thenReturn(List.of(existing));

        UserImportResult result = service.confirm(csv("""
                Ana Souza;ana@sp.gov.br;111;Norte 1;EE A
                Carla Outro Nome;carla@sp.gov.br;333;Norte 1;EE A
                """));

        assertEquals(new UserImportResult(1, 1, 1, 1), result);
        assertEquals("333", existing.getFunctionalId());
        assertSame(school, existing.getSchool());
        assertEquals("Carla Dias", existing.getName(), "nome não muda (D4)");
        assertEquals(Role.STUDENT, existing.getRole(), "perfil não muda (D4)");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NewUserData>> drafts = ArgumentCaptor.forClass(List.class);
        verify(userAdminService).createImported(drafts.capture());
        assertEquals(1, drafts.getValue().size());
        assertEquals("ana@sp.gov.br", drafts.getValue().get(0).email());
        assertSame(school, drafts.getValue().get(0).school());
    }

    @Test
    void estimatedDaysFollowsBulkDailyLimit() {
        assertEquals(0, service.estimatedDays(0));
        assertEquals(1, service.estimatedDays(200));
        assertEquals(3, service.estimatedDays(500));
    }
}
