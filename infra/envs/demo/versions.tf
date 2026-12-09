terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  # Terraform's notebook (state) lives in the bucket we created in the bootstrap step.
  # This block cannot use variables, so the values are written out.
  backend "s3" {
    bucket       = "evexa-tfstate-084769708739-ap-south-1"
    key          = "demo/terraform.tfstate"
    region       = "ap-south-1"
    encrypt      = true
    use_lockfile = true
  }
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      project     = var.project
      environment = var.environment
      layer       = "environment"
      managed_by  = "terraform"
    }
  }
}