# NOTE: this module requires the hashicorp/archive provider, declared in the
# root main.tf's required_providers block whenever this module is included.

data "archive_file" "handler" {
  type        = "zip"
  source_dir  = var.source_dir
  output_path = "${path.module}/.build/${var.project_name}-${var.environment}-lambda.zip"
}

resource "aws_iam_role" "lambda" {
  name = "${var.project_name}-${var.environment}-lambda-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "basic_execution" {
  role       = aws_iam_role.lambda.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_cloudwatch_log_group" "lambda" {
  name              = "/aws/lambda/${var.project_name}-${var.environment}"
  retention_in_days = 14
}

# TEMPLATE ONLY - a minimal Python 3.12 handler that returns 200 OK is
# generated alongside this bundle (lambda-src/handler.py). Replace it with
# your real function code, matching var.runtime/var.handler if you change
# language/entrypoint.
resource "aws_lambda_function" "main" {
  function_name    = "${var.project_name}-${var.environment}-function"
  role             = aws_iam_role.lambda.arn
  handler          = var.handler
  runtime          = var.runtime
  timeout          = var.timeout_seconds
  memory_size      = var.memory_mb
  filename         = data.archive_file.handler.output_path
  source_code_hash = data.archive_file.handler.output_base64sha256

  depends_on = [aws_cloudwatch_log_group.lambda, aws_iam_role_policy_attachment.basic_execution]

  tags = {
    Name = "${var.project_name}-${var.environment}-function"
  }
}
