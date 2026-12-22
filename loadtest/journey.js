// Jornada do professor na área do aluno: entra, abre a home, um curso, assiste uma aula
// (salvando a posição do vídeo a cada 15 s, como o player) e consulta anotações, certificados e avisos.
//
//   k6 run -e BASE_URL=https://... -e PROFILE=smoke journey.js
//
// PROFILE: smoke (1 usuário, ~3 min) · load (50 simultâneos, ~15 min) · stress (150 simultâneos, ~16 min)
// Nunca conclui aulas: concluir pode emitir certificado e enviar e-mail.
import { check, group, sleep } from "k6";
import { accountFor, api, json, loadAccounts, login } from "./lib.js";

const accounts = loadAccounts();

const PROFILES = {
  // Confere se o script e o ambiente funcionam (1 usuário, ~2 jornadas)
  smoke: [
    { duration: "5s", target: 1 },
    { duration: "2m30s", target: 1 },
  ],
  // 500 professores na primeira onda; ~10% ao mesmo tempo no pico
  load: [
    { duration: "3m", target: 50 },
    { duration: "10m", target: 50 },
    { duration: "2m", target: 0 },
  ],
  // 3x o pico esperado: onde começa a degradar (exige RATE_LIMIT_ENABLED=false, ver README)
  stress: [
    { duration: "6m", target: 150 },
    { duration: "8m", target: 150 },
    { duration: "2m", target: 0 },
  ],
};

const profile = __ENV.PROFILE || "smoke";

export const options = {
  scenarios: {
    professores: {
      executor: "ramping-vus",
      startVUs: 0,
      stages: PROFILES[profile],
      gracefulRampDown: "30s",
    },
  },
  thresholds: {
    // Homologação (Render + Neon gratuitos): metas folgadas. Na AWS, apertar para p(95)<500
    http_req_failed: ["rate<0.01"],
    "http_req_duration{name:GET /learning/home}": ["p(95)<1500"],
    "http_req_duration{name:GET /learning/courses/:id}": ["p(95)<1500"],
    "http_req_duration{name:GET /learning/lessons/:id}": ["p(95)<1500"],
    "http_req_duration{name:PUT /learning/lessons/:id/position}": ["p(95)<1000"],
    checks: ["rate>0.99"],
  },
};

/** Tempo de "leitura" entre telas, como uma pessoa (segundos). */
function think(min, max) {
  sleep(min + Math.random() * (max - min));
}

let loggedIn = false;
let courseId = null;

/** Escolhe um curso já matriculado; se não houver, matricula no primeiro disponível sem pré-requisito pendente. */
function pickCourse(home) {
  if (home.continueLearning && home.continueLearning.courseId) return home.continueLearning.courseId;
  if (home.myCourses.length) return home.myCourses[0].id;
  const available = home.availableCourses.find((c) => !c.locked);
  if (!available) return null;
  const res = api("POST", `/learning/courses/${available.id}/enroll`, undefined, "POST /learning/courses/:id/enroll");
  check(res, { "matrícula 200": (r) => r.status === 200 });
  return res.status === 200 ? available.id : null;
}

export default function () {
  // Cada VU entra uma vez e mantém a sessão (renova sozinho a cada 15 min)
  if (!loggedIn) {
    loggedIn = login(accountFor(accounts));
    if (!loggedIn) {
      sleep(30);
      return;
    }
    api("GET", "/auth/me", undefined, "GET /auth/me");
  }

  let lessonId = null;

  group("home", () => {
    const res = api("GET", "/learning/home", undefined, "GET /learning/home");
    check(res, { "home 200": (r) => r.status === 200 });
    api("GET", "/notices/unread-count", undefined, "GET /notices/unread-count");
    const home = json(res);
    if (home && !courseId) courseId = pickCourse(home);
  });
  think(3, 8);
  if (!courseId) return;

  group("curso", () => {
    const res = api("GET", `/learning/courses/${courseId}`, undefined, "GET /learning/courses/:id");
    check(res, { "curso 200": (r) => r.status === 200 });
    const course = json(res);
    if (!course || !course.modules) return;
    const lessons = course.modules.flatMap((m) => m.lessons);
    const next = (course.resume && course.resume.lessonId) || (lessons.find((l) => !l.completed) || lessons[0] || {}).id;
    lessonId = next || null;
  });
  think(2, 5);
  if (!lessonId) return;

  group("aula", () => {
    const res = api("GET", `/learning/lessons/${lessonId}`, undefined, "GET /learning/lessons/:id");
    check(res, { "aula 200": (r) => r.status === 200 });
    api("GET", `/learning/lessons/${lessonId}/notes`, undefined, "GET /learning/lessons/:id/notes");

    // Assiste ~1 min: o player salva a posição a cada 15 s
    let position = Math.floor(Math.random() * 600);
    for (let i = 0; i < 4; i++) {
      sleep(15);
      position += 15;
      const save = api(
        "PUT",
        `/learning/lessons/${lessonId}/position`,
        { positionSeconds: position },
        "PUT /learning/lessons/:id/position",
      );
      check(save, { "posição 204": (r) => r.status === 204 });
    }
  });
  think(2, 5);

  // De vez em quando, as outras abas da área do aluno
  if (Math.random() < 0.3) {
    group("abas", () => {
      api("GET", "/learning/notes", undefined, "GET /learning/notes");
      think(2, 4);
      api("GET", "/learning/certificates", undefined, "GET /learning/certificates");
      api("GET", "/notices", undefined, "GET /notices");
    });
    think(3, 6);
  }
}
