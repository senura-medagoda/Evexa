output "vpc_id" {
  value = aws_vpc.main.id
}

output "public_subnet_id" {
  value = aws_subnet.public.id
}

output "private_subnet_ids" {
  value = aws_subnet.private[*].id
}

output "web_security_group_id" {
  value = aws_security_group.web.id
}

output "db_security_group_id" {
  value = aws_security_group.db.id
}

output "web_instance_profile_name" {
  value = aws_iam_instance_profile.web.name
}
output "web_instance_id" {
  value = aws_instance.web.id
}

output "web_public_ip" {
  value = aws_eip.web.public_ip
}

output "public_hostname" {
  value = local.public_hostname
}

output "app_url" {
  value = "https://${local.public_hostname}"
}

output "db_endpoint" {
  value = aws_db_instance.main.address
}

output "parameter_prefix" {
  value = local.param_prefix
}