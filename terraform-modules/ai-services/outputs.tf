output "policy_arn" {
  description = "IAM policy ARN granting the AI service permissions"
  value       = aws_iam_policy.ai_services.arn
}
