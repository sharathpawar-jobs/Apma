variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "vpc_id" {
  description = "VPC ID"
  type        = string
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for ECS tasks"
  type        = list(string)
}

variable "alb_target_group_arn" {
  description = "ALB target group ARN"
  type        = string
}

variable "security_group_id" {
  description = "Security group ID to attach to the ECS tasks (create it once in the root config and share it with any module - e.g. the database - that needs to allow ingress from the app, to avoid a circular module dependency)"
  type        = string
}

variable "ecr_repository_url" {
  description = "ECR repository URL"
  type        = string
}

variable "container_port" {
  description = "Container port"
  type        = number
  default     = 8080
}

variable "health_check_path" {
  description = "Health check path"
  type        = string
  default     = "/actuator/health"
}

variable "cpu" {
  description = "CPU units"
  type        = number
  default     = 512
}

variable "memory" {
  description = "Memory in MB"
  type        = number
  default     = 1024
}

variable "desired_count" {
  description = "Desired task count"
  type        = number
  default     = 2
}

variable "max_count" {
  description = "Max task count for autoscaling"
  type        = number
  default     = 6
}

variable "enable_autoscaling" {
  description = "Enable auto scaling"
  type        = bool
  default     = true
}

variable "log_retention_days" {
  description = "CloudWatch log retention days"
  type        = number
  default     = 30
}

variable "environment_variables" {
  description = "Container environment variables (non-sensitive - use `secrets` for anything sensitive)"
  type = list(object({
    name  = string
    value = string
  }))
  default = []
}

variable "secrets" {
  description = "Container secrets pulled from Secrets Manager/SSM at task start (e.g. DB credentials). Use the \"<secretArn>:<jsonKey>::\" valueFrom form to pull one field out of a JSON secret."
  type = list(object({
    name      = string
    valueFrom = string
  }))
  default = []
}

variable "secrets_manager_arns" {
  description = "Secrets Manager secret ARNs the task execution role needs read access to, to resolve the `secrets` block above"
  type        = list(string)
  default     = []
}
