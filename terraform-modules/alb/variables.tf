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

variable "public_subnet_ids" {
  description = "Public subnet IDs for ALB"
  type        = list(string)
}

variable "target_port" {
  description = "Target port for the target group"
  type        = number
  default     = 8080
}

variable "health_check_path" {
  description = "Health check path"
  type        = string
  default     = "/actuator/health"
}

variable "certificate_arn" {
  description = "ACM certificate ARN for HTTPS (empty = HTTP only)"
  type        = string
  default     = ""
}

variable "internal" {
  description = "Whether the ALB is internal"
  type        = bool
  default     = false
}

variable "target_type" {
  description = "Target group target type - \"ip\" for Fargate/EKS-with-awsvpc pods (the default), \"instance\" for ECS-on-EC2 (dynamic host ports) or standalone EC2 Auto Scaling Groups"
  type        = string
  default     = "ip"
}
