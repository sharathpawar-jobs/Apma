locals {
  widgets = concat(
    var.ecs_cluster_name != "" ? [{
      type = "metric"
      properties = {
        title  = "ECS CPU & Memory Utilization"
        region = var.aws_region
        period = 300
        stat   = "Average"
        metrics = [
          ["AWS/ECS", "CPUUtilization", "ClusterName", var.ecs_cluster_name, "ServiceName", var.ecs_service_name],
          ["AWS/ECS", "MemoryUtilization", "ClusterName", var.ecs_cluster_name, "ServiceName", var.ecs_service_name]
        ]
      }
    }] : [],
    var.alb_arn_suffix != "" ? [{
      type = "metric"
      properties = {
        title  = "ALB Requests & 5xx Errors"
        region = var.aws_region
        period = 300
        stat   = "Sum"
        metrics = [
          ["AWS/ApplicationELB", "RequestCount", "LoadBalancer", var.alb_arn_suffix],
          ["AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "LoadBalancer", var.alb_arn_suffix]
        ]
      }
    }] : [],
    var.lambda_function_name != "" ? [{
      type = "metric"
      properties = {
        title  = "Lambda Invocations, Errors & Throttles"
        region = var.aws_region
        period = 300
        stat   = "Sum"
        metrics = [
          ["AWS/Lambda", "Invocations", "FunctionName", var.lambda_function_name],
          ["AWS/Lambda", "Errors", "FunctionName", var.lambda_function_name],
          ["AWS/Lambda", "Throttles", "FunctionName", var.lambda_function_name]
        ]
      }
    }] : [],
    var.autoscaling_group_name != "" ? [{
      type = "metric"
      properties = {
        title  = "EC2 Auto Scaling Group CPU Utilization"
        region = var.aws_region
        period = 300
        stat   = "Average"
        metrics = [
          ["AWS/EC2", "CPUUtilization", "AutoScalingGroupName", var.autoscaling_group_name]
        ]
      }
    }] : [],
  )
}

resource "aws_cloudwatch_dashboard" "main" {
  dashboard_name = "${var.project_name}-${var.environment}"

  dashboard_body = jsonencode({
    widgets = [
      for idx, w in local.widgets : merge(w, { x = 0, y = idx * 6, width = 24, height = 6 })
    ]
  })
}

resource "aws_cloudwatch_metric_alarm" "ecs_cpu_high" {
  count               = var.ecs_cluster_name != "" ? 1 : 0
  alarm_name          = "${var.project_name}-${var.environment}-ecs-cpu-high"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 3
  metric_name         = "CPUUtilization"
  namespace           = "AWS/ECS"
  period              = 300
  statistic           = "Average"
  threshold           = var.cpu_alarm_threshold
  alarm_description   = "${var.project_name}-${var.environment} ECS service CPU utilization is high"
  alarm_actions       = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []
  ok_actions          = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []

  dimensions = {
    ClusterName = var.ecs_cluster_name
    ServiceName = var.ecs_service_name
  }
}

resource "aws_cloudwatch_metric_alarm" "alb_5xx_high" {
  count               = var.alb_arn_suffix != "" ? 1 : 0
  alarm_name          = "${var.project_name}-${var.environment}-alb-5xx-high"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 1
  metric_name         = "HTTPCode_Target_5XX_Count"
  namespace           = "AWS/ApplicationELB"
  period              = 300
  statistic           = "Sum"
  threshold           = var.error_alarm_threshold
  alarm_description   = "${var.project_name}-${var.environment} ALB is returning elevated 5xx errors"
  alarm_actions       = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []
  ok_actions          = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []

  dimensions = {
    LoadBalancer = var.alb_arn_suffix
  }
}

resource "aws_cloudwatch_metric_alarm" "lambda_errors_high" {
  count               = var.lambda_function_name != "" ? 1 : 0
  alarm_name          = "${var.project_name}-${var.environment}-lambda-errors-high"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 1
  metric_name         = "Errors"
  namespace           = "AWS/Lambda"
  period              = 300
  statistic           = "Sum"
  threshold           = var.error_alarm_threshold
  alarm_description   = "${var.project_name}-${var.environment} Lambda function is returning elevated errors"
  alarm_actions       = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []
  ok_actions          = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []

  dimensions = {
    FunctionName = var.lambda_function_name
  }
}

resource "aws_cloudwatch_metric_alarm" "asg_cpu_high" {
  count               = var.autoscaling_group_name != "" ? 1 : 0
  alarm_name          = "${var.project_name}-${var.environment}-asg-cpu-high"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 3
  metric_name         = "CPUUtilization"
  namespace           = "AWS/EC2"
  period              = 300
  statistic           = "Average"
  threshold           = var.cpu_alarm_threshold
  alarm_description   = "${var.project_name}-${var.environment} EC2 Auto Scaling Group CPU utilization is high"
  alarm_actions       = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []
  ok_actions          = var.sns_topic_arn != "" ? [var.sns_topic_arn] : []

  dimensions = {
    AutoScalingGroupName = var.autoscaling_group_name
  }
}
