# ------------------------------------------------------------------ Geral

variable "region" {
  description = "Região AWS. Ainda em decisão (sprint-6.md, D3). Ex.: sa-east-1 (São Paulo)."
  type        = string
}

variable "project" {
  description = "Prefixo dos nomes dos recursos."
  type        = string
  default     = "impactar"
}

variable "environment" {
  description = "Nome do ambiente."
  type        = string
  default     = "prod"
}

variable "domain_name" {
  description = "Domínio .com.br registrado no Registro.br (ex.: impactarformacao.com.br). O front fica no domínio raiz e em www; a API em api.<domínio>."
  type        = string
}

variable "alarm_email" {
  description = "E-mail que recebe os alarmes do CloudWatch (precisa confirmar a inscrição no e-mail que a AWS envia)."
  type        = string
}

# ------------------------------------------------------------------ Rede

variable "vpc_cidr" {
  description = "Faixa de IPs da VPC."
  type        = string
  default     = "10.20.0.0/16"
}

# ------------------------------------------------------------------ Banco (D5: Multi-AZ + backup diário)

variable "db_instance_class" {
  description = "Tamanho do RDS. db.t4g.small (2 vCPU, 2 GB) atende a primeira onda de 500 professores."
  type        = string
  default     = "db.t4g.small"
}

variable "db_allocated_storage" {
  description = "Disco inicial do RDS, em GB (cresce sozinho até db_max_allocated_storage)."
  type        = number
  default     = 20
}

variable "db_max_allocated_storage" {
  description = "Limite do crescimento automático do disco, em GB."
  type        = number
  default     = 100
}

variable "db_engine_version" {
  description = "Versão principal do PostgreSQL (a CI usa a 16)."
  type        = string
  default     = "16"
}

variable "db_backup_retention_days" {
  description = "Dias de retenção do backup automático diário do RDS."
  type        = number
  default     = 7
}

# ------------------------------------------------------------------ API (D4, D9)

variable "api_cpu" {
  description = "CPU da task da API (1024 = 1 vCPU)."
  type        = number
  default     = 512
}

variable "api_memory" {
  description = "Memória da task da API, em MB."
  type        = number
  default     = 1024
}

variable "api_desired_count" {
  description = "Quantidade de instâncias da API. D9: 1 no lançamento (rate limiting em memória)."
  type        = number
  default     = 1
}

variable "api_image_tag" {
  description = "Tag inicial da imagem no ECR. Depois do primeiro deploy, o GitHub Actions troca a imagem e o Terraform não mexe mais nela."
  type        = string
  default     = "latest"
}

variable "terms_version" {
  description = "Versão do termo de uso (TERMS_VERSION da API)."
  type        = string
  default     = "2026-12"
}

# ------------------------------------------------------------------ Front-end (D6: Amplify)

variable "github_repository" {
  description = "Repositório no formato dono/nome."
  type        = string
  default     = "AlexandreIr/impactar_repo"
}

variable "github_branch" {
  description = "Branch publicada em produção."
  type        = string
  default     = "master"
}

variable "github_access_token" {
  description = "Token do GitHub para o Amplify ler o repositório (só na criação). Passar por TF_VAR_github_access_token, nunca no tfvars."
  type        = string
  sensitive   = true
}

variable "sentry_dsn_frontend" {
  description = "NEXT_PUBLIC_SENTRY_DSN do front (público por natureza). Vazio desliga o Sentry no navegador."
  type        = string
  default     = ""
}

variable "csp_mode" {
  description = "CSP_MODE do front: report-only (padrão) ou enforce (S6-04)."
  type        = string
  default     = "report-only"

  validation {
    condition     = contains(["report-only", "enforce"], var.csp_mode)
    error_message = "csp_mode deve ser report-only ou enforce."
  }
}
