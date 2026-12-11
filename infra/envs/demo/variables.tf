variable "region" {
  description = "AWS region."
  type        = string
  default     = "ap-south-1"
}

variable "project" {
  description = "Project name, used in resource names and tags."
  type        = string
  default     = "evexa"
}

variable "environment" {
  description = "Environment name."
  type        = string
  default     = "demo"
}

variable "vpc_cidr" {
  description = "IP range of the private network."
  type        = string
  default     = "10.0.0.0/16"
}

variable "instance_type" {
  description = "EC2 size for the web server (x86, because our Docker images are built for x86)."
  type        = string
  default     = "t3.small"
}

variable "db_instance_class" {
  description = "RDS size."
  type        = string
  default     = "db.t4g.micro"
}

variable "db_name" {
  description = "Name of the MySQL database."
  type        = string
  default     = "evexa"
}

variable "db_username" {
  description = "MySQL user name."
  type        = string
  default     = "evexa"
}

variable "admin_email" {
  description = "E-mail of the first administrator account the app creates at startup."
  type        = string
  default     = "admin@evexa.local"
}
variable "alert_email" {
  description = "Where alarm e-mails are sent."
  type        = string
}