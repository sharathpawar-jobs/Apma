output "topic_arn" {
  description = "SNS topic ARN"
  value       = aws_sns_topic.main.arn
}
