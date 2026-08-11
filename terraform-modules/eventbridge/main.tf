# Custom event bus for application domain events. No rules/targets are
# created here - wire those up once you know which events you actually need
# to route and where (Lambda, SQS, Step Functions, etc.).
resource "aws_cloudwatch_event_bus" "main" {
  name = "${var.project_name}-${var.environment}-events"

  tags = {
    Name = "${var.project_name}-${var.environment}-events"
  }
}
