variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "aws_region" {
  description = "AWS region"
  type        = string
}

variable "ecs_cluster_name" {
  description = "ECS cluster name"
  type        = string
}

variable "ecs_service_name" {
  description = "ECS service name"
  type        = string
}

variable "alb_arn_suffix" {
  description = "ALB ARN suffix (from the alb module's arn_suffix output)"
  type        = string
}

variable "cpu_alarm_threshold" {
  description = "ECS CPU utilization % that triggers the high-CPU alarm"
  type        = number
  default     = 80
}

variable "error_alarm_threshold" {
  description = "ALB 5xx count (per period) that triggers the error-rate alarm"
  type        = number
  default     = 10
}

variable "sns_topic_arn" {
  description = "Optional SNS topic ARN to notify on alarm state changes. Leave blank to skip notifications (dashboard/alarms still work, they just won't page anyone)."
  type        = string
  default     = ""
}
