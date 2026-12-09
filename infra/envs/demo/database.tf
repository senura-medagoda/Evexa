# A strong random password. Only letters and digits, so it is safe inside a JDBC URL.
resource "random_password" "db" {
  length  = 24
  special = false
}

# RDS needs subnets in at least two zones. These are the two PRIVATE subnets.
resource "aws_db_subnet_group" "main" {
  name       = "${local.name}-db-subnets"
  subnet_ids = aws_subnet.private[*].id

  tags = { Name = "${local.name}-db-subnets" }
}

resource "aws_db_instance" "main" {
  identifier = "${local.name}-mysql"

  engine         = "mysql"
  engine_version = "8.4"
  instance_class = var.db_instance_class

  allocated_storage = 20
  storage_type      = "gp3"
  storage_encrypted = true

  db_name  = var.db_name
  username = var.db_username
  password = random_password.db.result

  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.db.id]
  publicly_accessible    = false
  multi_az               = false

  backup_retention_period    = 1
  auto_minor_version_upgrade = true
  apply_immediately          = true

  # Demo environment: no final snapshot and no delete protection, so "terraform destroy" works.
  skip_final_snapshot = true
  deletion_protection = false

  tags = { Name = "${local.name}-mysql" }
}