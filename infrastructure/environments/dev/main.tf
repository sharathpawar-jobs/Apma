# P1 fix (marketplace-readiness item 10): this file previously described a
# different, never-applied environment (us-east-1, db.t3.medium, database
# name "modernize_platform") while the real dev environment was provisioned
# manually straight to AWS. Values below now match the live environment
# (confirmed via `aws rds describe-db-instances`, `aws ecs describe-services`,
# `aws ecs describe-task-definition` in ap-south-1 on 2026-08-17).
#
# IMPORTANT: this describes the current environment for reference - it has
# NOT been imported into Terraform state. Running `terraform apply` against
# it today would attempt to recreate every resource, which already exists.
# `terraform import` for each resource (VPC, ECS cluster/service, RDS
# instance, security groups, subnets) must happen first; that's deliberately
# out of scope here since a mismatched import can make a later plan/apply
# destroy live resources.
terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.30"
    }
  }

  backend "s3" {
    bucket = "REPLACE_WITH_YOUR_STATE_BUCKET"
    key    = "platform/dev/terraform.tfstate"
    region = "ap-south-1"
  }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "modernize-platform"
      Environment = "dev"
      ManagedBy   = "terraform"
    }
  }
}

# VPC for the platform
module "vpc" {
  source = "../../modules/vpc"

  project_name = var.project_name
  environment  = var.environment
  vpc_cidr     = var.vpc_cidr
}

# ECS Cluster for platform services
module "ecs" {
  source = "../../modules/ecs"

  project_name       = var.project_name
  environment        = var.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids
  public_subnet_ids  = module.vpc.public_subnet_ids
  container_image    = var.container_image
  container_port     = 8080
  cpu                = 512
  memory             = 1024
  desired_count      = 2
}

# RDS PostgreSQL for platform data
module "rds" {
  source = "../../modules/rds"

  project_name       = var.project_name
  environment        = var.environment
  vpc_id             = module.vpc.vpc_id
  private_subnet_ids = module.vpc.private_subnet_ids
  ecs_security_group_id = module.ecs.security_group_id
  instance_class     = "db.t3.micro"
  engine_version     = "16.14"
  database_name      = "appdb"
}

output "vpc_id" {
  value = module.vpc.vpc_id
}

output "ecs_cluster_arn" {
  value = module.ecs.cluster_arn
}

output "rds_endpoint" {
  value = module.rds.endpoint
}

output "alb_dns_name" {
  value = module.ecs.alb_dns_name
}
