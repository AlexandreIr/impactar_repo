output "name_servers" {
  description = "Cadastrar no Registro.br (DNS do domínio) para a zona do Route 53 assumir o domínio."
  value       = aws_route53_zone.main.name_servers
}

output "frontend_url" {
  description = "Endereço da plataforma."
  value       = "https://${var.domain_name}"
}

output "amplify_default_domain" {
  description = "Endereço provisório do front no Amplify (funciona antes do domínio)."
  value       = "https://${var.github_branch}.${aws_amplify_app.frontend.default_domain}"
}

output "api_url" {
  description = "Endereço da API (usado só pelo servidor do Next.js)."
  value       = "https://${local.api_domain}"
}

output "ecr_repository_url" {
  description = "Repositório das imagens da API."
  value       = aws_ecr_repository.api.repository_url
}

output "api_secret_name" {
  description = "Segredo a preencher com os valores da API (infra/README.md)."
  value       = aws_secretsmanager_secret.api.name
}

output "db_endpoint" {
  description = "Endereço do banco (só acessível de dentro da VPC)."
  value       = aws_db_instance.main.address
}

output "db_master_secret_arn" {
  description = "Segredo com usuário e senha do banco, gerado pelo RDS."
  value       = aws_db_instance.main.master_user_secret[0].secret_arn
}

# Valores para o GitHub (Settings → Secrets and variables → Actions → Variables), usados no deploy
output "github_actions_variables" {
  description = "Variáveis do repositório para o workflow de deploy."
  value = {
    AWS_REGION          = var.region
    AWS_DEPLOY_ROLE_ARN = aws_iam_role.github_deploy.arn
    ECR_REPOSITORY      = aws_ecr_repository.api.name
    ECS_CLUSTER         = aws_ecs_cluster.main.name
    ECS_SERVICE         = aws_ecs_service.api.name
    ECS_TASK_FAMILY     = aws_ecs_task_definition.api.family
  }
}
