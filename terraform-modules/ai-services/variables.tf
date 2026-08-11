variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "ecs_task_role_name" {
  description = "Name of the ECS task IAM role to attach AI service permissions to"
  type        = string
}
