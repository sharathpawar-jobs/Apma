variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "alb_arn" {
  description = "ALB ARN to associate the Web ACL with"
  type        = string
}
