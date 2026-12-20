# Segredos da API (D12). O Terraform cria só o "cofre"; os valores são preenchidos à mão, uma vez,
# pelo console ou pela CLI (ver infra/README.md). Assim nenhum segredo passa pelo Git nem pelo state.
#
# Formato (JSON):
# {
#   "JWT_SECRET": "...",            # openssl rand -base64 48
#   "BREVO_API_KEY": "...",
#   "BREVO_FROM": "...",
#   "GMAIL_USERNAME": "...",
#   "GMAIL_APP_PASSWORD": "...",
#   "SENTRY_DSN": "..."
# }

locals {
  # Chaves lidas pela task da API (ecs.tf). Todas precisam existir no JSON, mesmo vazias.
  api_secret_keys = ["JWT_SECRET", "BREVO_API_KEY", "BREVO_FROM", "GMAIL_USERNAME", "GMAIL_APP_PASSWORD", "SENTRY_DSN"]
}

resource "aws_secretsmanager_secret" "api" {
  name        = "${local.name}/api"
  description = "Segredos da API impactar (preenchidos à mão; ver infra/README.md)"

  # 7 dias para desfazer uma exclusão acidental
  recovery_window_in_days = 7
}
