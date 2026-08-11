output "event_bus_name" {
  description = "Custom event bus name"
  value       = aws_cloudwatch_event_bus.main.name
}

output "event_bus_arn" {
  description = "Custom event bus ARN"
  value       = aws_cloudwatch_event_bus.main.arn
}
