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