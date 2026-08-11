output "cluster_arn" {
  description = "ECS cluster ARN"
  value       = aws_ecs_cluster.main.arn
}

output "cluster_name" {
  description = "ECS cluster name"
  value       = aws_ecs_cluster.main.name
}

output "service_name" {
  description = "ECS service name"
  value       = aws_ecs_service.main.name
}

output "task_definition_arn" {
  description = "Task definition ARN"
  value       = aws_ecs_task_definition.main.arn
}

output "security_group_id" {
  description = "ECS tasks security group ID (passthrough of the security_group_id input)"
  value       = var.security_group_id
}

output "task_role_arn" {
  description = "ECS task IAM role ARN"
  value       = aws_iam_role.ecs_task.arn
}

output "task_role_name" {
  description = "ECS task IAM role name - for attaching additional policies (e.g. ai-services) conditionally from root"
  value       = aws_iam_role.ecs_task.name
}
