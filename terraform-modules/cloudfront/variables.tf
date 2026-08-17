variable "project_name" {
  description = "Project name"
  type        = string
}

variable "environment" {
  description = "Environment"
  type        = string
}

variable "origin_domain_name" {
  description = "Domain name to use as the CloudFront origin - the ALB DNS name for ALB-fronted platforms, or the API Gateway domain (no scheme) for the Lambda platform"
  type        = string
}

variable "origin_protocol_policy" {
  description = "CloudFront origin protocol policy - \"http-only\" for an ALB origin (the default), \"https-only\" for an API Gateway origin (API Gateway HTTP APIs are HTTPS-only)"
  type        = string
  default     = "http-only"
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
