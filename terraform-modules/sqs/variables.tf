variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "visibility_timeout_seconds" {
  description = "Time a message is invisible to other consumers after being received"
  type        = number
  default     = 30
}

variable "message_retention_seconds" {
  description = "How long messages are retained (default 4 days)"
  type        = number
  default     = 345600
}

variable "max_receive_count" {
  description = "Number of failed receives before a message moves to the dead-letter queue"
  type        = number
  default     = 5
}
