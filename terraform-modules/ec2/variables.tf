variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for the EC2 instances"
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

variable "instance_type" {
  description = "EC2 instance type"
  type        = string
  default     = "t3.small"
}

variable "min_size" {
  description = "Minimum instance count"
  type        = number
  default     = 2
}

variable "max_size" {
  description = "Maximum instance count"
  type        = number
  default     = 4
}

variable "desired_capacity" {
  description = "Desired instance count"
  type        = number
  default     = 2
}
