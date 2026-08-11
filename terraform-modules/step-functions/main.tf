resource "aws_iam_role" "sfn" {
  name = "${var.project_name}-${var.environment}-sfn-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "states.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

# TEMPLATE ONLY - a single Pass state that immediately succeeds. Replace
# "definition" below with your actual workflow before using this in
# production; add IAM permissions to aws_iam_role.sfn for whatever
# Lambda/ECS/other resources your real state machine invokes.
resource "aws_sfn_state_machine" "main" {
  name     = "${var.project_name}-${var.environment}-workflow"
  role_arn = aws_iam_role.sfn.arn

  definition = jsonencode({
    Comment = "TEMPLATE - replace with your real workflow"
    StartAt = "Placeholder"
    States = {
      Placeholder = {
        Type   = "Pass"
        Result = "Replace this state machine definition with your real workflow"
        End    = true
      }
    }
  })

  tags = {
    Name = "${var.project_name}-${var.environment}-workflow"
  }
}
