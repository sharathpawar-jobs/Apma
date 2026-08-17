output "autoscaling_group_name" {
  description = "EC2 Auto Scaling Group name"
  value       = aws_autoscaling_group.ec2.name
}

output "launch_template_id" {
  description = "Launch template ID"
  value       = aws_launch_template.ec2.id
}
