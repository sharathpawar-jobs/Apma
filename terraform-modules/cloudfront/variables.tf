variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "alb_dns_name" {
  description = "ALB DNS name to use as the CloudFront origin"
  type        = string
}

variable "default_ttl" {
  description = "Default cache TTL in seconds (0 = don't cache by default, suitable for a dynamic API/app)"
  type        = number
  default     = 0
}

variable "max_ttl" {
  description = "Maximum cache TTL in seconds"
  type        = number
  default     = 86400
}

variable "price_class" {
  description = "CloudFront price class (PriceClass_100 = cheapest, US/Canada/Europe only)"
  type        = string
  default     = "PriceClass_100"
}
