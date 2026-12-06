variable "region" {
  description = "AWS region for everything in this project."
  type        = string
  default     = "ap-south-1"
}

variable "project" {
  description = "Short project name, used in resource names and tags."
  type        = string
  default     = "evexa"
}

variable "ecr_images_to_keep" {
  description = "How many images to keep in each ECR repository."
  type        = number
  default     = 10
}