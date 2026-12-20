package br.com.impactar.privacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Fluxo completo da LGPD com o contexto (banco do DB_URL; tudo é desfeito ao final). */
@SpringBootTest
@Transactional
class PrivacyRoutesTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID ana;
    private UUID admin;
    private String email;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc = new JdbcTemplate(dataSource);
        email = UUID.randomUUID() + "@teste.local";
        ana = user("Ana Titular", email, "STUDENT");
        admin = user("Admin", UUID.randomUUID() + "@teste.local", "ADMIN");
        UUID courseId = jdbc.queryForObject(
                "insert into courses (title, instructor_id, is_published) values ('Curso', ?, true) returning id",
                UUID.class, admin);
        jdbc.update("""
                insert into lesson_notes (user_id, course_id, course_title, module_title, lesson_title, content)
                values (?, ?, 'Curso', 'Módulo', 'Aula', 'minha anotação')
                """, ana, courseId);
        jdbc.update("""
                insert into certificates (user_id, course_id, verification_code, holder_name, title)
                values (?, ?, ?, 'Ana Titular', 'Curso')
                """, ana, courseId, UUID.randomUUID().toString().substring(0, 20));
    }

    private UUID user(String name, String mail, String role) {
        return jdbc.queryForObject(
                "insert into users (name, email, password_hash, role) values (?, ?, 'hash', ?) returning id",
                UUID.class, name, mail, role);
    }

    private static RequestPostProcessor as(UUID userId, String role) {
        return jwt()
                .jwt(token -> token.subject(userId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void exportBringsOnlyTheOwnData() throws Exception {
        mvc.perform(get("/privacy/me/export").with(as(ana, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cadastro.email").value(email))
                .andExpect(jsonPath("$.anotacoes[0].texto").value("minha anotação"))
                .andExpect(jsonPath("$.certificados.length()").value(1));
        mvc.perform(get("/privacy/me/export").with(as(admin, "ADMIN")))
                .andExpect(jsonPath("$.anotacoes.length()").value(0));
    }

    @Test
    void requestThenAdminCompletesKeepingTheCertificate() throws Exception {
        mvc.perform(post("/privacy/me/deletion-request").with(as(ana, "STUDENT")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pending").value(true));
        mvc.perform(post("/privacy/me/deletion-request").with(as(ana, "STUDENT"))).andExpect(status().isCreated());
        UUID requestId = jdbc.queryForObject(
                "select id from data_deletion_requests where user_id = ? and status = 'PENDING'", UUID.class, ana);

        mvc.perform(post("/admin/deletion-requests/{id}/complete", requestId).with(as(admin, "ADMIN")))
                .andExpect(status().isNoContent());

        Map<String, Object> user = jdbc.queryForMap(
                "select name, email, active, functional_id from users where id = ?", ana);
        assertEquals("Usuário removido", user.get("name"));
        assertEquals("removido-" + ana + "@invalid", user.get("email"));
        assertEquals(false, user.get("active"));
        assertEquals(0, jdbc.queryForObject("select count(*) from lesson_notes where user_id = ?", Integer.class, ana));
        assertEquals("Ana Titular", jdbc.queryForObject(
                "select holder_name from certificates where user_id = ?", String.class, ana));
        mvc.perform(post("/admin/deletion-requests/{id}/complete", requestId).with(as(admin, "ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void titularCancelsAndOnlyAdminsSeeTheList() throws Exception {
        mvc.perform(post("/privacy/me/deletion-request").with(as(ana, "STUDENT")));
        mvc.perform(delete("/privacy/me/deletion-request").with(as(ana, "STUDENT"))).andExpect(status().isNoContent());
        mvc.perform(get("/privacy/me/deletion-request").with(as(ana, "STUDENT")))
                .andExpect(jsonPath("$.pending").value(false));

        mvc.perform(get("/admin/deletion-requests").with(as(ana, "STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/deletion-requests").with(as(ana, "INSTRUCTOR"))).andExpect(status().isForbidden());
    }
}
