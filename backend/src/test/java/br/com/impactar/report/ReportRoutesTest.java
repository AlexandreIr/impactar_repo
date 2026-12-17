package br.com.impactar.report;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Permissões e SQL do painel com o contexto completo (banco do DB_URL; o registro de auditoria da exportação é desfeito). */
@SpringBootTest
@Transactional
class ReportRoutesTest {

    private static final String DASHBOARD = "/admin/dashboard";
    private static final String EXPORT = "/admin/reports/progress.csv";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static RequestPostProcessor as(String role) {
        return jwt()
                .jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void onlyAdminsCanAccess() throws Exception {
        for (String path : new String[] {DASHBOARD, EXPORT}) {
            mvc.perform(get(path).with(as("STUDENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(as("INSTRUCTOR"))).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void dashboardAcceptsEveryFilter() throws Exception {
        mvc.perform(get(DASHBOARD).with(as("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get(DASHBOARD).with(as("ADMIN"))
                .param("directorateId", UUID.randomUUID().toString())
                .param("schoolId", UUID.randomUUID().toString())
                .param("trailId", UUID.randomUUID().toString())
                .param("certificateDays", "30")).andExpect(status().isOk());
        mvc.perform(get(DASHBOARD).with(as("ADMIN")).param("certificateDays", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void exportStreamsTheCsv() throws Exception {
        MvcResult started = mvc.perform(get(EXPORT).with(as("ADMIN")))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult finished = mvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn();

        String csv = new String(finished.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFFnome;email;"), csv);
    }
}
