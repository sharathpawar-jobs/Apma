variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for the EC2 capacity"
  type        = list(string)
}

variable "security_group_id" {
  description = "Security group ID to attach to the EC2 instances"
  type        = string
}

variable "alb_target_group_arn" {
  description = "ALB target group ARN (must use target_type = \"instance\")"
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
  description = "CPU units per task"
  type        = number
  default     = 512
}

variable "memory" {
  description = "Memory (MB) per task"
  type        = number
  default     = 1024
}

variable "desired_count" {
  description = "Desired task count"
  type        = number
  default     = 2
}

variable "instance_type" {
  description = "EC2 instance type backing the ECS cluster"
  type        = string
  default     = "t3.medium"
}

variable "min_size" {
  description = "Minimum EC2 capacity"
  type        = number
  default     = 2
}

variable "max_size" {
  description = "Maximum EC2 capacity"
  type        = number
  default     = 4
}

variable "desired_capacity" {
  description = "Desired EC2 capacity"
  type        = number
  default     = 2
}

variable "log_retention_days" {
  description = "CloudWatch log retention days"
  type        = number
  default     = 30
}

variable "environment_variables" {
  description = "Container environment variables (non-sensitive)"
  type = list(object({
    name  = string
    value = string
  }))
  default = []
}

variable "secrets" {
  description = "Container secrets pulled from Secrets Manager at task start"
  type = list(object({
    name      = string
    valueFrom = string
  }))
  default = []
}

variable "secrets_manager_arns" {
  description = "Secrets Manager ARNs the task execution role needs read access to"
  type        = list(string)
  default     = []
}
