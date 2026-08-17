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

output "task_role_name" {
  description = "ECS task IAM role name - for attaching additional policies conditionally from root"
  value       = aws_iam_role.ecs_task.name
}

output "autoscaling_group_name" {
  description = "EC2 Auto Scaling Group name backing the ECS cluster"
  value       = aws_autoscaling_group.ecs_ec2.name
}
