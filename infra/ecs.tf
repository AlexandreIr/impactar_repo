# API: imagem no ECR, rodando no ECS Fargate (D4) atrás do load balancer.
#
# Depois do primeiro apply, quem troca a versão da imagem é o deploy (GitHub Actions, deploy.tf).
# Por isso o Terraform ignora mudanças na task definition do serviço.

resource "aws_ecr_repository" "api" {
  name                 = "${local.name}-api"
  image_tag_mutability = "IMMUTABLE"

  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "api" {
  repository = aws_ecr_repository.api.name

  policy = jsonencode({
    rules = [{
      rulePriority = 1
      description  = "Guarda as 30 imagens mais recentes (rollback)"
      selection = {
        tagStatus   = "any"
        countType   = "imageCountMoreThan"
        countNumber = 30
      }
      action = { type = "expire" }
    }]
  })
}

resource "aws_cloudwatch_log_group" "api" {
  name              = "/ecs/${local.name}-api"
  retention_in_days = 30
}

resource "aws_ecs_cluster" "main" {
  name = local.name

  setting {
    name  = "containerInsights"
    value = "enabled"
  }
}

# ------------------------------------------------------------------ Permissões da task

data "aws_iam_policy_document" "ecs_tasks_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

# Usado pelo ECS para baixar a imagem, escrever logs e ler os segredos na inicialização
resource "aws_iam_role" "api_execution" {
  name               = "${local.name}-api-execution"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume.json
}

resource "aws_iam_role_policy_attachment" "api_execution" {
  role       = aws_iam_role.api_execution.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

data "aws_iam_policy_document" "api_execution_secrets" {
  statement {
    actions = ["secretsmanager:GetSecretValue"]
    resources = [
      aws_secretsmanager_secret.api.arn,
      aws_db_instance.main.master_user_secret[0].secret_arn,
    ]
  }
}

resource "aws_iam_role_policy" "api_execution_secrets" {
  name   = "read-secrets"
  role   = aws_iam_role.api_execution.id
  policy = data.aws_iam_policy_document.api_execution_secrets.json
}

# Usado pelo código da API. Hoje ela não chama nenhum serviço da AWS: papel sem permissões
resource "aws_iam_role" "api_task" {
  name               = "${local.name}-api-task"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume.json
}

# ------------------------------------------------------------------ Task e serviço

locals {
  db_secret_arn = aws_db_instance.main.master_user_secret[0].secret_arn

  api_environment = {
    DB_URL             = "jdbc:postgresql://${aws_db_instance.main.address}:${aws_db_instance.main.port}/${aws_db_instance.main.db_name}?sslmode=require"
    COOKIE_SECURE      = "true"
    FRONTEND_URL       = "https://${var.domain_name}"
    MAIL_ENABLED       = "true"
    TERMS_VERSION      = var.terms_version
    SENTRY_ENVIRONMENT = var.environment
    # Cliente → Amplify (CloudFront) → servidor do Next.js → ALB. Validar o IP real em homologação (infra/README.md)
    APP_RATELIMIT_CLIENTIP = "FIRST_FORWARDED"
  }
}

resource "aws_ecs_task_definition" "api" {
  family                   = "${local.name}-api"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.api_cpu
  memory                   = var.api_memory
  execution_role_arn       = aws_iam_role.api_execution.arn
  task_role_arn            = aws_iam_role.api_task.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([{
    name      = "api"
    image     = "${aws_ecr_repository.api.repository_url}:${var.api_image_tag}"
    essential = true

    portMappings = [{ containerPort = 8080, protocol = "tcp" }]

    environment = [for name, value in local.api_environment : { name = name, value = value }]

    secrets = concat(
      [
        { name = "DB_USERNAME", valueFrom = "${local.db_secret_arn}:username::" },
        { name = "DB_PASSWORD", valueFrom = "${local.db_secret_arn}:password::" },
      ],
      [for key in local.api_secret_keys : { name = key, valueFrom = "${aws_secretsmanager_secret.api.arn}:${key}::" }],
    )

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.api.name
        awslogs-region        = var.region
        awslogs-stream-prefix = "api"
      }
    }
  }])
}

resource "aws_ecs_service" "api" {
  name            = "${local.name}-api"
  cluster         = aws_ecs_cluster.main.id
  task_definition = aws_ecs_task_definition.api.arn
  desired_count   = var.api_desired_count
  launch_type     = "FARGATE"

  # Spring Boot + Flyway demoram para subir: o load balancer só checa a saúde depois de 3 min
  health_check_grace_period_seconds = 180

  # Troca de versão sem parar: sobe a nova, espera ficar saudável, derruba a antiga
  deployment_minimum_healthy_percent = 100
  deployment_maximum_percent         = 200

  # Versão nova que não fica saudável volta sozinha para a anterior
  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  network_configuration {
    subnets          = aws_subnet.public[*].id
    security_groups  = [aws_security_group.api.id]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.api.arn
    container_name   = "api"
    container_port   = 8080
  }

  depends_on = [aws_lb_listener.https]

  lifecycle {
    # A imagem é trocada pelo deploy (GitHub Actions), não pelo Terraform
    ignore_changes = [task_definition]
  }
}
