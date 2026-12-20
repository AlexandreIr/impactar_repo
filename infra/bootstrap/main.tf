# Bootstrap (rodar UMA vez, com state local): cria o bucket S3 que guarda o state do Terraform principal.
#
#   cd infra/bootstrap
#   terraform init
#   terraform apply -var="region=sa-east-1"
#
# O nome do bucket sai no output e vai para o infra/backend.hcl.

terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

variable "region" {
  description = "Região AWS (a mesma do ambiente principal)."
  type        = string
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project   = "impactar"
      ManagedBy = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}

resource "aws_s3_bucket" "state" {
  # O ID da conta no nome evita colisão (nomes de bucket são globais)
  bucket = "impactar-tfstate-${data.aws_caller_identity.current.account_id}"

  lifecycle {
    prevent_destroy = true
  }
}

resource "aws_s3_bucket_versioning" "state" {
  bucket = aws_s3_bucket.state.id

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "state" {
  bucket = aws_s3_bucket.state.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "state" {
  bucket                  = aws_s3_bucket.state.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

output "state_bucket" {
  description = "Bucket do state: copie para o infra/backend.hcl."
  value       = aws_s3_bucket.state.bucket
}
