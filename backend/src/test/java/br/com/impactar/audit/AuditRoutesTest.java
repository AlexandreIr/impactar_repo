package br.com.impactar.audit;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Registro e consulta com o contexto completo (banco do DB_URL; tudo é desfeito ao final). */
@SpringBootTest
@Transactional
class AuditRoutesTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataSource dataSource;

    private final String mark = "Auditoria " + UUID.randomUUID();
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID adminId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc = new JdbcTemplate(dataSource);
        adminId = jdbc.queryForObject(
                "insert into users (name, email, password_hash, role) values (?, ?, 'hash', 'ADMIN') returning id",
                UUID.class, mark, UUID.randomUUID() + "@teste.local");
    }

    private static RequestPostProcessor as(UUID userId, String role) {
        return jwt()
                .jwt(token -> token.subject(userId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void createdCourseAppearsWithAuthorAndFilters() throws Exception {
        mvc.perform(post("/instructor/courses").with(as(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Curso auditado\",\"workloadHours\":10}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/admin/audit").with(as(adminId, "ADMIN"))
                        .param("category", "CONTENT").param("search", mark))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("Curso criado"))
                .andExpect(jsonPath("$.content[0].actorName").value(mark))
                .andExpect(jsonPath("$.content[0].targetLabel").value("Curso auditado"));
        mvc.perform(get("/admin/audit").with(as(adminId, "ADMIN"))
                        .param("category", "USERS").param("search", mark))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/admin/audit").with(as(adminId, "ADMIN")).param("to", "2000-01-01"))
                .andExpect(jsonPath("$.content[*].actorName").value(not(hasItem(mark))));
    }

    @Test
    void refusedActionLeavesNoRecord() throws Exception {
        mvc.perform(post("/instructor/courses").with(as(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \",\"workloadHours\":10}"))
                .andExpect(status().isBadRequest());

        assertEquals(0, jdbc.queryForObject(
                "select count(*) from audit_logs where actor_id = ?", Integer.class, adminId));
    }

    @Test
    void onlyAdminsCanRead() throws Exception {
        mvc.perform(get("/admin/audit").with(as(adminId, "STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/audit").with(as(adminId, "INSTRUCTOR"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/audit")).andExpect(status().isUnauthorized());
    }
}
