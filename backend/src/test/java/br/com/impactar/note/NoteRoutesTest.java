package br.com.impactar.note;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Rotas e SQL das anotações com o contexto completo (banco do DB_URL; tudo é desfeito ao final). */
@SpringBootTest
@Transactional
class NoteRoutesTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID ana;
    private UUID lessonId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc = new JdbcTemplate(dataSource);
        ana = user("STUDENT");
        UUID courseId = insert(
                "insert into courses (title, instructor_id, is_published) values ('Curso', ?, true) returning id",
                user("INSTRUCTOR"));
        UUID moduleId = insert(
                "insert into modules (course_id, title, order_index) values (?, 'Módulo', 0) returning id", courseId);
        lessonId = insert("""
                insert into lessons (module_id, title, video_url, order_index)
                values (?, 'Aula', 'https://www.youtube.com/watch?v=aaaaaaaaaaa', 0) returning id
                """, moduleId);
        jdbc.update("insert into enrollments (user_id, course_id) values (?, ?)", ana, courseId);
    }

    private UUID user(String role) {
        return insert("insert into users (name, email, password_hash, role) values ('Teste', ?, 'hash', ?) returning id",
                UUID.randomUUID() + "@teste.local", role);
    }

    private UUID insert(String sql, Object... args) {
        return jdbc.queryForObject(sql, UUID.class, args);
    }

    private static RequestPostProcessor as(UUID userId, String role) {
        return jwt()
                .jwt(token -> token.subject(userId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions create(UUID userId, String text, int position) throws Exception {
        return mvc.perform(post("/learning/lessons/{id}/notes", lessonId).with(as(userId, "STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + text + "\",\"positionSeconds\":" + position + "}"));
    }

    private UUID noteId() {
        return jdbc.queryForObject("select id from lesson_notes where user_id = ?", UUID.class, ana);
    }

    @Test
    void severalNotesPerLessonInVideoOrder() throws Exception {
        create(ana, "depois", 90).andExpect(status().isCreated());
        create(ana, "antes", 30).andExpect(status().isCreated());

        mvc.perform(get("/learning/lessons/{id}/notes", lessonId).with(as(ana, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].content").value("antes"))
                .andExpect(jsonPath("$[1].positionSeconds").value(90));
    }

    @Test
    void noteSurvivesTheLessonWithItsTitle() throws Exception {
        create(ana, "texto", 30).andExpect(status().isCreated());
        jdbc.update("delete from lessons where id = ?", lessonId);

        mvc.perform(get("/learning/notes").with(as(ana, "STUDENT")))
                .andExpect(jsonPath("$[0].lessonId").isEmpty())
                .andExpect(jsonPath("$[0].lessonTitle").value("Aula"))
                .andExpect(jsonPath("$[0].content").value("texto"));
        mvc.perform(put("/learning/notes/{id}", noteId()).with(as(ana, "STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"novo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("novo"));
    }

    @Test
    void nobodyElseReachesTheNoteNotEvenAnAdmin() throws Exception {
        create(ana, "privada", 30).andExpect(status().isCreated());
        UUID admin = user("ADMIN");

        mvc.perform(get("/learning/notes").with(as(admin, "ADMIN"))).andExpect(content().json("[]"));
        mvc.perform(get("/learning/lessons/{id}/notes", lessonId).with(as(admin, "ADMIN")))
                .andExpect(content().json("[]"));
        mvc.perform(delete("/learning/notes/{id}", noteId()).with(as(admin, "ADMIN")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/learning/notes")).andExpect(status().isUnauthorized());
    }

    @Test
    void creatingRequiresEnrollment() throws Exception {
        create(user("STUDENT"), "x", 0).andExpect(status().isForbidden());
    }

    @Test
    void blankTextIsRefused() throws Exception {
        create(ana, "  ", 0).andExpect(status().isBadRequest());
    }
}
