# Infraestrutura de produção — AWS (Terraform)

Sprint 6 (`claude/sprint-6.md`). **Ainda não aplicada:** a conta AWS sai em 2027. Enquanto isso, o workflow `Infra` confere formatação e sintaxe a cada PR.

## O que é criado

| Arquivo | Recursos |
|---|---|
| `network.tf` | VPC em 2 zonas, sub-redes públicas (load balancer e API) e privadas (banco), security groups |
| `database.tf` | RDS PostgreSQL 16 **Multi-AZ**, backup automático **diário** (7 dias), criptografado, só TLS, sem acesso público |
| `ecs.tf` | ECR (imagens da API), ECS Fargate (1 instância), logs no CloudWatch (30 dias) |
| `load-balancer.tf` | ALB com HTTPS (TLS 1.2+) em `api.<domínio>`, HTTP redireciona |
| `dns.tf` | Zona do Route 53, certificado da API |
| `frontend.tf` | Amplify Hosting (Next.js SSR) no domínio raiz e em `www`, publica a cada push na `master` |
| `secrets.tf` | Secrets Manager com os segredos da API (valores preenchidos à mão) |
| `deploy.tf` | Papel do GitHub Actions via OIDC (só a `master` publica a API) |
| `monitoring.tf` | Alarmes por e-mail: API fora do ar, erros 5xx, lentidão, CPU e memória; banco com CPU, disco e conexões |

**Escolhas que reduzem custo:** sem NAT Gateway (a API sai à internet com IP público, mas só aceita conexão do load balancer); uma instância da API; banco `db.t4g.small`.

**Custo estimado:** ~US$ 150–200/mês (o banco Multi-AZ é metade). Estimativa grosseira: conferir na calculadora da AWS quando a região for decidida.

## Pré-requisitos

- Terraform 1.10+ e AWS CLI, logado na conta com permissão de administrador (só para o primeiro apply).
- Domínio `.com.br` registrado no Registro.br.
- Token do GitHub com acesso de leitura ao repositório (o Amplify usa na criação).

## Primeira vez (ordem)

```bash
# 1. Bucket do state (uma vez por conta)
cd infra/bootstrap
terraform init
terraform apply -var="region=sa-east-1"          # anote o output state_bucket

# 2. Configuração
cd ..
cp backend.hcl.example backend.hcl                # preencha bucket e região
cp terraform.tfvars.example terraform.tfvars      # preencha região, domínio e e-mail
export TF_VAR_github_access_token=ghp_...

# 3. Infra
terraform init -backend-config=backend.hcl
terraform plan -out=prod.tfplan                   # revise antes
terraform apply prod.tfplan
```

O apply para no certificado da API até o passo 4 ser feito: rode o 4 e, se o apply expirar, rode-o de novo.

4. **Registro.br:** no domínio, troque o DNS para os 4 servidores do output `name_servers`. A propagação leva de minutos a algumas horas.
5. **Segredos da API:** preencha o segredo do output `api_secret_name`:
   ```bash
   aws secretsmanager put-secret-value --secret-id impactar-prod/api --secret-string '{
     "JWT_SECRET": "'"$(openssl rand -base64 48)"'",
     "BREVO_API_KEY": "...", "BREVO_FROM": "...",
     "GMAIL_USERNAME": "...", "GMAIL_APP_PASSWORD": "...",
     "SENTRY_DSN": "..."
   }'
   ```
   Todas as chaves precisam existir, mesmo vazias.
6. **GitHub:** copie o output `github_actions_variables` para **Settings → Secrets and variables → Actions → Variables** (são variáveis, não segredos).
7. **Primeiro deploy da API:** rode o workflow de deploy. Até ele rodar, o serviço não tem imagem e fica tentando subir (esperado).
8. **Alarmes:** confirme a inscrição no e-mail que a AWS envia.
9. Commit do `.terraform.lock.hcl` gerado no `init` (fixa as versões dos providers).

## Conferir em homologação (antes de abrir para os professores)

- [ ] Build do front no Amplify passa (Next.js 16 + `proxy.ts`). Se não passar: plano B é o Next.js em contêiner no ECS.
- [ ] **IP real no rate limiting:** o caminho é cliente → Amplify → servidor do Next.js → ALB. Errar 5 senhas de um computador e conferir que outro computador continua entrando. Se todos forem bloqueados juntos, ajustar `APP_RATELIMIT_CLIENTIP` em `ecs.tf`.
- [ ] Sessão em tempo real (`/auth/session/events`) continua aberta por mais de 1 minuto.
- [ ] E-mails saem pelo Brevo.

## Mudanças do dia a dia

- **Nova versão da API:** merge na `master` → workflow de deploy (não precisa de Terraform).
- **Nova versão do front:** merge na `master` → Amplify publica sozinho.
- **Mudança de infraestrutura:** PR alterando `infra/` → `terraform plan` → revisão → `terraform apply`.

## Proteções

- Banco com `deletion_protection` e snapshot final: `terraform destroy` não apaga o banco.
- State versionado e criptografado no S3, com lock.
- Nenhum segredo no Git nem no state (senha do banco gerada pelo RDS; segredos da API preenchidos à mão).
