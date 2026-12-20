terraform {
  # 1.10+: lock do state no próprio S3 (use_lockfile), sem tabela DynamoDB
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }

  # Configuração parcial: bucket e região vêm do backend.hcl (ver backend.hcl.example)
  #   terraform init -backend-config=backend.hcl
  backend "s3" {
    key          = "impactar/prod/terraform.tfstate"
    encrypt      = true
    use_lockfile = true
  }
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project     = var.project
      Environment = var.environment
      ManagedBy   = "terraform"
    }
  }
}

data "aws_availability_zones" "available" {
  state = "available"
}

data "aws_caller_identity" "current" {}
