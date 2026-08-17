variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "lambda_invoke_arn" {
  description = "Lambda function invoke ARN (module.function.invoke_arn from terraform-modules/lambda)"
  type        = string
}

variable "lambda_function_name" {
  description = "Lambda function name (module.function.function_name from terraform-modules/lambda)"
  type        = string
}

variable "log_retention_days" {
  description = "CloudWatch access-log retention days"
  type        = number
  default     = 30
}
