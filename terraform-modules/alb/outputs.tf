output "alb_arn" {
  description = "ALB ARN"
  value       = aws_lb.main.arn
}

output "arn_suffix" {
  description = "ALB ARN suffix (the app/<name>/<id> form CloudWatch metric dimensions need)"
  value       = aws_lb.main.arn_suffix
}

output "dns_name" {
  description = "ALB DNS name"
  value       = aws_lb.main.dns_name
}

output "zone_id" {
  description = "ALB hosted zone ID"
  value       = aws_lb.main.zone_id
}

output "target_group_arn" {
  description = "Target group ARN"
  value       = aws_lb_target_group.main.arn
}

output "security_group_id" {
  description = "ALB security group ID"
  value       = aws_security_group.alb.id
}

output "http_listener_arn" {
  description = "HTTP listener ARN"
  value       = aws_lb_listener.http.arn
}
