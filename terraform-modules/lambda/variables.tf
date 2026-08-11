variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "source_dir" {
  description = "Local directory containing the handler source (a starter is generated at lambda-src/handler.py alongside this Terraform bundle - customize it, then re-run terraform apply)"
  type        = string
  default     = "../../lambda-src"
}

variable "handler" {
  description = "Lambda handler entrypoint (module.function)"
  type        = string
  default     = "handler.lambda_handler"
}

variable "runtime" {
  description = "Lambda runtime"
  type        = string
  default     = "python3.12"
}

variable "timeout_seconds" {
  description = "Function timeout"
  type        = number
  default     = 30
}

variable "memory_mb" {
  description = "Function memory (MB)"
  type        = number
  default     = 256
}
