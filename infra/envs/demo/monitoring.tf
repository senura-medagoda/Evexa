resource "aws_sns_topic" "alerts" {
  name = "${local.name}-alerts"
}

resource "aws_sns_topic_subscription" "email" {
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

locals {
  alarms = {
    web-status-check = {
      namespace   = "AWS/EC2"
      metric      = "StatusCheckFailed"
      dim_name    = "InstanceId"
      dim_value   = aws_instance.web.id
      statistic   = "Maximum"
      operator    = "GreaterThanThreshold"
      threshold   = 0
      description = "The web server failed an AWS health check."
    }
    web-cpu-high = {
      namespace   = "AWS/EC2"
      metric      = "CPUUtilization"
      dim_name    = "InstanceId"
      dim_value   = aws_instance.web.id
      statistic   = "Average"
      operator    = "GreaterThanThreshold"
      threshold   = 80
      description = "Web server CPU above 80% for 10 minutes."
    }
    db-cpu-high = {
      namespace   = "AWS/RDS"
      metric      = "CPUUtilization"
      dim_name    = "DBInstanceIdentifier"
      dim_value   = aws_db_instance.main.identifier
      statistic   = "Average"
      operator    = "GreaterThanThreshold"
      threshold   = 80
      description = "Database CPU above 80% for 10 minutes."
    }
    db-storage-low = {
      namespace   = "AWS/RDS"
      metric      = "FreeStorageSpace"
      dim_name    = "DBInstanceIdentifier"
      dim_value   = aws_db_instance.main.identifier
      statistic   = "Minimum"
      operator    = "LessThanThreshold"
      threshold   = 2147483648
      description = "Database has less than 2 GB of free storage."
    }
  }
}

resource "aws_cloudwatch_metric_alarm" "this" {
  for_each = local.alarms

  alarm_name          = "${local.name}-${each.key}"
  alarm_description   = each.value.description
  namespace           = each.value.namespace
  metric_name         = each.value.metric
  statistic           = each.value.statistic
  comparison_operator = each.value.operator
  threshold           = each.value.threshold
  period              = 300
  evaluation_periods  = 2
  treat_missing_data  = "notBreaching"

  dimensions = {
    (each.value.dim_name) = each.value.dim_value
  }

  alarm_actions = [aws_sns_topic.alerts.arn]
  ok_actions    = [aws_sns_topic.alerts.arn]
}