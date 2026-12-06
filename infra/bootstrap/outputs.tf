output "state_bucket_name" {
  description = "Bucket that holds Terraform state for the main environment."
  value       = aws_s3_bucket.state.id
}

output "ecr_repository_urls" {
  description = "Where Jenkins pushes the Docker images."
  value       = { for name, repo in aws_ecr_repository.app : name => repo.repository_url }
}