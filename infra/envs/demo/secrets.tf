locals {
  param_prefix = "/${var.project}/${var.environment}"

  # Free hostname that points at the server's fixed IP, e.g. 13-232-10-5.sslip.io
  public_hostname = "${replace(aws_eip.web.public_ip, ".", "-")}.sslip.io"
}

resource "random_password" "jwt" {
  length  = 64
  special = false
}

resource "random_password" "admin" {
  length  = 20
  special = false
}

# ---- Ordinary settings (not secret) ----
resource "aws_ssm_parameter" "plain" {
  for_each = {
    DB_HOST         = aws_db_instance.main.address
    DB_NAME         = var.db_name
    DB_USERNAME     = var.db_username
    ADMIN_EMAIL     = var.admin_email
    PUBLIC_HOSTNAME = local.public_hostname
  }

  name  = "${local.param_prefix}/${each.key}"
  type  = "String"
  value = each.value
}

# ---- Secrets (encrypted) ----
resource "aws_ssm_parameter" "db_password" {
  name  = "${local.param_prefix}/DB_PASSWORD"
  type  = "SecureString"
  value = random_password.db.result
}

resource "aws_ssm_parameter" "jwt_secret" {
  name  = "${local.param_prefix}/JWT_SECRET"
  type  = "SecureString"
  value = random_password.jwt.result
}

resource "aws_ssm_parameter" "admin_password" {
  name  = "${local.param_prefix}/ADMIN_PASSWORD"
  type  = "SecureString"
  value = random_password.admin.result
}