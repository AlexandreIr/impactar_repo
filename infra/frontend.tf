# Front-end no AWS Amplify Hosting (D6), com SSR do Next.js.
#
# O Amplify publica sozinho a cada push na branch de produção (deploy contínuo do front).
# Next.js 16.2+ é suportado, inclusive o proxy.ts (docs.aws.amazon.com/amplify/latest/userguide/ssr-amplify-support.html).
# Validar no primeiro deploy; se o build não passar, o plano B é o Next.js em contêiner no ECS, atrás do mesmo ALB.

resource "aws_amplify_app" "frontend" {
  name         = "${local.name}-frontend"
  repository   = "https://github.com/${var.github_repository}"
  access_token = var.github_access_token
  platform     = "WEB_COMPUTE"

  # Monorepo: o Next.js fica em frontend/
  build_spec = <<-YAML
    version: 1
    applications:
      - appRoot: frontend
        frontend:
          phases:
            preBuild:
              commands:
                - npm ci
            build:
              commands:
                - npm run build
          artifacts:
            baseDirectory: .next
            files:
              - '**/*'
          cache:
            paths:
              - node_modules/**/*
              - .next/cache/**/*
  YAML

  environment_variables = {
    AMPLIFY_MONOREPO_APP_ROOT = "frontend"
    # Lida no build (rewrites de /api/*): o servidor do Next.js chama a API por HTTPS
    API_URL                        = "https://${local.api_domain}"
    NEXT_PUBLIC_SENTRY_DSN         = var.sentry_dsn_frontend
    NEXT_PUBLIC_SENTRY_ENVIRONMENT = var.environment
    CSP_MODE                       = var.csp_mode
    NEXT_TELEMETRY_DISABLED        = "1"
  }

  # O token só é usado na criação; trocar o token não deve recriar o app
  lifecycle {
    ignore_changes = [access_token]
  }
}

resource "aws_amplify_branch" "production" {
  app_id            = aws_amplify_app.frontend.id
  branch_name       = var.github_branch
  stage             = "PRODUCTION"
  framework         = "Next.js - SSR"
  enable_auto_build = true
}

# Domínio raiz e www. O Amplify emite e renova o certificado HTTPS sozinho
resource "aws_amplify_domain_association" "main" {
  app_id      = aws_amplify_app.frontend.id
  domain_name = var.domain_name

  sub_domain {
    branch_name = aws_amplify_branch.production.branch_name
    prefix      = ""
  }

  sub_domain {
    branch_name = aws_amplify_branch.production.branch_name
    prefix      = "www"
  }

  # Só termina depois que o Registro.br aponta para a zona do Route 53
  wait_for_verification = false
}
