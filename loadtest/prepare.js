// Prepara as contas de teste (uma vez): primeiro acesso com a senha recebida por e-mail,
// aceite do termo e troca para a senha comum do teste.
//
//   k6 run -e BASE_URL=https://... -e ACCOUNTS_FILE=./first-access.json -e NEW_PASSWORD='...' prepare.js
//
// first-access.json: [{ "email": "...", "password": "<senha do e-mail de boas-vindas>" }]
// Depois, monte o accounts.json com os mesmos e-mails e a NEW_PASSWORD.
import { check, fail, sleep } from "k6";
import { api, json, loadAccounts, login } from "./lib.js";

const NEW_PASSWORD = __ENV.NEW_PASSWORD;
if (!NEW_PASSWORD || NEW_PASSWORD.length < 8) fail("Defina NEW_PASSWORD (mínimo 8 caracteres)");

const accounts = loadAccounts();

export const options = {
  // Uma conta por vez: respeita o rate limiting de login
  vus: 1,
  iterations: accounts.length,
};

export default function () {
  const account = accounts[__ITER];
  if (!login(account)) return;

  const me = json(api("GET", "/auth/me"));
  if (!me) return;

  if (!me.termsAccepted) {
    const res = api("POST", "/auth/terms/accept", { version: me.termsVersion });
    check(res, { "termo aceito": (r) => r.status === 200 || r.status === 204 });
  }

  if (me.mustChangePassword) {
    const res = api("POST", "/auth/change-password", {
      currentPassword: account.password,
      newPassword: NEW_PASSWORD,
    });
    check(res, { "senha trocada": (r) => r.status === 200 || r.status === 204 });
  }

  console.log(`ok: ${account.email}`);
  sleep(2);
}
