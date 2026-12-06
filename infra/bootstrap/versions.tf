terraform {
  required_version = ">= 1.9"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.region

  # Every resource created by this project gets these tags automatically.
  # They make costs and ownership visible in the AWS console.
  default_tags {
    tags = {
      project    = var.project
      layer      = "foundation"
      managed_by = "terraform"
    }
  }
}