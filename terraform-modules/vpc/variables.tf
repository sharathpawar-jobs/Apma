variable "project_name" {
  description = "Project name for resource naming"
  type        = string
}

variable "environment" {
  description = "Environment (dev, staging, prod)"
  type        = string
}

variable "vpc_cidr" {
  description = "CIDR block for the VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "az_count" {
  description = "Number of availability zones"
  type        = number
  default     = 2
}

variable "nat_gateway_count" {
  description = "Number of NAT gateways: 0 disables outbound internet from private subnets, 1 puts a single shared NAT gateway in the first AZ, 2+ gives up to one dedicated NAT gateway per AZ (true HA - no cross-AZ NAT traffic). Values above az_count are treated as az_count."
  type        = number
  default     = 1

  validation {
    condition     = var.nat_gateway_count >= 0
    error_message = "nat_gateway_count must be 0 or greater."
  }
}
