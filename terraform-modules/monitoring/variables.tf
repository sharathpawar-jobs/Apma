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
  description = "ECS cluster name - leave blank to omit the ECS widget/alarm (e.g. for the EKS/Lambda/EC2 platforms)"
  type        = string
  default     = ""
}

variable "ecs_service_name" {
  description = "ECS service name"
  type        = string
  default     = ""
}

variable "alb_arn_suffix" {
  description = "ALB ARN suffix (from the alb module's arn_suffix output) - leave blank to omit the ALB widget/alarm (e.g. for the Lambda platform, which fronts with API Gateway instead)"
  type        = string
  default     = ""
}

variable "lambda_function_name" {
  description = "Lambda function name - leave blank to omit the Lambda widget/alarm"
  type        = string
  default     = ""
}

variable "autoscaling_group_name" {
  description = "EC2 Auto Scaling Group name - leave blank to omit the ASG CPU widget/alarm (e.g. for Fargate/Lambda, which have no EC2 capacity)"
  type        = string
  default     = ""
}

variable "cpu_alarm_threshold" {
  description = "CPU/utilization % that triggers the high-CPU alarm"
  type        = number
  default     = 80
}

variable "error_alarm_threshold" {
  description = "Error/5xx count (per period) that triggers the error-rate alarm"
  type        = number
  default     = 10
}

variable "sns_topic_arn" {
  description = "Optional SNS topic ARN to notify on alarm state changes. Leave blank to skip notifications (dashboard/alarms still work, they just won't page anyone)."
  type        = string
  default     = ""
}
