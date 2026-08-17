output "api_endpoint" {
  description = "HTTP API invoke URL"
  value       = aws_apigatewayv2_api.main.api_endpoint
}

output "api_id" {
  description = "HTTP API ID"
  value       = aws_apigatewayv2_api.main.id
}
