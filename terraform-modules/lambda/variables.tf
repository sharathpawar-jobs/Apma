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

variable "environment_variables" {
  description = "Function environment variables (non-sensitive - use secrets_manager_arns for anything sensitive)"
  type        = map(string)
  default     = {}
}

variable "subnet_ids" {
  description = "Private subnet IDs to attach the function to (VPC access, e.g. to reach RDS) - leave empty for a non-VPC function (faster cold starts, no private-resource access)"
  type        = list(string)
  default     = []
}

variable "security_group_ids" {
  description = "Security group IDs for the function's VPC attachment - required when subnet_ids is set"
  type        = list(string)
  default     = []
}

variable "secrets_manager_arns" {
  description = "Secrets Manager ARNs the function's role needs read access to (e.g. DB credentials) - the function reads these at runtime, they are never injected as plaintext env vars"
  type        = list(string)
  default     = []
}
