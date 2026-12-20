# Operação em produção — AWS

Sprint 6 (S6-06). Vale a partir da criação da infraestrutura (`infra/README.md`). Homologação continua no `DEPLOY.md` (Render + Vercel + Neon).

| Parte | Onde roda | Como publica |
|---|---|---|
| Front (Next.js) | AWS Amplify | Sozinho, a cada push na `master` |
| API (Spring Boot) | ECS Fargate | Workflow **Deploy API**, depois da CI verde na `master` |
| Banco | RDS PostgreSQL Multi-AZ | Migrations do Flyway na subida da API |
| Infraestrutura | Terraform (`infra/`) | `terraform plan` + `apply`, à mão, depois do PR |

---

## 1. Publicar uma versão

1. Merge do PR na `master`.
2. A CI roda; verde, o **Deploy API** constrói a imagem (tag = SHA do commit), envia ao ECR e troca a versão no ECS.
3. O ECS sobe a versão nova ao lado da antiga e só derruba a antiga quando a nova responde em `/api/actuator/health`. Sem parada.
4. O Amplify publica o front em paralelo.

**Migration nova:** o Flyway roda na subida da versão nova, antes de ela receber tráfego. Por isso as migrations precisam ser compatíveis com a versão anterior durante a troca (só criar, nunca renomear ou apagar no mesmo deploy). Nenhuma migration destrutiva ou de atualização sem pedido expresso.

## 2. Voltar para a versão anterior (rollback)

**Automático:** se a versão nova não ficar saudável, o ECS volta sozinho para a anterior e o workflow falha (aviso no GitHub).

**Manual (a versão nova sobe, mas tem um bug):**
1. GitHub → **Actions → Deploy API → Run workflow**.
2. Em *image_tag*, informe o SHA do último commit bom (aba Actions, deploy anterior verde, ou `git log`).
3. Leva ~5 minutos. O ECR guarda as 30 últimas imagens.

**Front:** Amplify → app → branch `master` → escolher um build anterior → **Redeploy this version**.

**Migration já aplicada não volta com o rollback.** Se a versão anterior não funcionar com o banco novo, a correção é uma versão nova (não um rollback).

## 3. Restaurar o banco

O RDS faz backup automático **diário** (03:00–04:00, horário de Brasília) e guarda **7 dias**, com restauração para **qualquer minuto** desse período (point-in-time).

**Multi-AZ já cobre falha de servidor:** se a máquina principal cair, a cópia em espera assume sozinha em 1–2 minutos, sem perder dados. A restauração abaixo é para **dados apagados ou corrompidos**.

1. Console → RDS → `impactar-prod` → **Actions → Restore to point in time**.
2. Escolha o minuto anterior ao problema; nome da nova instância: `impactar-prod-restaurado`. Mesmas configurações de rede (sub-rede `impactar-prod`, security group `impactar-prod-db`).
3. **Recuperar só alguns dados (mais comum):** conecte nas duas instâncias pela API (ou por um bastion), exporte o que se perdeu da restaurada e importe na principal. Depois, apague a restaurada.
4. **Trocar o banco inteiro (raro):** combinar janela de manutenção, apontar `DB_URL` para a restaurada (atualizar o Terraform), e só depois apagar a antiga.

Teste de restauração: uma vez antes do lançamento (Sprint 7) e depois a cada 6 meses.

## 4. Ver o que está acontecendo

| O quê | Onde |
|---|---|
| Logs da API | CloudWatch → Log groups → `/ecs/impactar-prod-api` (30 dias) |
| Erros com detalhe | Sentry |
| Alarmes | E-mail (SNS) e CloudWatch → Alarms |
| Saúde da API | `https://api.<domínio>/api/actuator/health` |
| Build do front | Amplify → app → branch `master` |

**Alarmes configurados:** API sem instância saudável (3 min), mais de 20 erros 5xx em 5 min, 95% das respostas acima de 2 s, CPU ou memória da API altas, CPU do banco alta, menos de 2 GB livres no banco, mais de 80 conexões no banco.

## 5. Segredos

- Banco: usuário e senha gerados e guardados pelo RDS (Secrets Manager); a API recebe na subida.
- API: segredo `impactar-prod/api` (JWT, Brevo, Gmail, Sentry). Para trocar um valor: atualizar o segredo e forçar um novo deploy da API (Actions → Deploy API → Run workflow, vazio).
- **Trocar o `JWT_SECRET` desloga todo mundo.**
- GitHub: nenhuma chave da AWS; o deploy assume um papel via OIDC, só a partir da `master`.

## 6. Mudar a infraestrutura

1. PR alterando `infra/` (o workflow **Infra** confere formatação e sintaxe).
2. `terraform plan` e revisão do que muda; atenção a qualquer recurso marcado para **destruir/recriar**.
3. Merge e `terraform apply` do mesmo plano.

**Aumentar a API:** `api_cpu` / `api_memory` (mais recursos) ou `api_desired_count` (mais instâncias; antes, rate limiting em Redis, D9).
