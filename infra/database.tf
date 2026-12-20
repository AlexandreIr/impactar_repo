# Banco: RDS PostgreSQL Multi-AZ (D5), backup automático diário, criptografado, sem acesso público.
# A senha do usuário master é gerada e guardada pelo próprio RDS no Secrets Manager (nunca passa pelo Terraform).

resource "aws_db_subnet_group" "main" {
  name       = local.name
  subnet_ids = aws_subnet.private[*].id
}

resource "aws_db_parameter_group" "main" {
  name   = "${local.name}-pg${var.db_engine_version}"
  family = "postgres${var.db_engine_version}"

  # Só aceita conexão com TLS
  parameter {
    name  = "rds.force_ssl"
    value = "1"
  }

  # Registra consultas acima de 1 s (diagnóstico de lentidão), sem os valores dos parâmetros
  parameter {
    name  = "log_min_duration_statement"
    value = "1000"
  }

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_db_instance" "main" {
  identifier     = local.name
  engine         = "postgres"
  engine_version = var.db_engine_version
  instance_class = var.db_instance_class

  db_name                     = "impactar"
  username                    = "impactar"
  manage_master_user_password = true

  allocated_storage     = var.db_allocated_storage
  max_allocated_storage = var.db_max_allocated_storage
  storage_type          = "gp3"
  storage_encrypted     = true

  # D5: cópia em espera em outra zona, com troca automática se o servidor principal cair
  multi_az = true

  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.db.id]
  parameter_group_name   = aws_db_parameter_group.main.name
  publicly_accessible    = false

  # D5: backup automático diário. Janelas em UTC: 06:00–07:00 = 03:00–04:00 em Brasília
  backup_retention_period  = var.db_backup_retention_days
  backup_window            = "06:00-07:00"
  maintenance_window       = "sun:07:30-sun:08:30"
  copy_tags_to_snapshot    = true
  delete_automated_backups = false

  auto_minor_version_upgrade = true
  apply_immediately          = false

  # Proteções contra exclusão acidental
  deletion_protection       = true
  skip_final_snapshot       = false
  final_snapshot_identifier = "${local.name}-final"

  enabled_cloudwatch_logs_exports = ["postgresql"]
}
