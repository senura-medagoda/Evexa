# Newest Amazon Linux 2023 image (x86). AWS publishes its id as a public parameter.
data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

resource "aws_instance" "web" {
  ami                    = nonsensitive(data.aws_ssm_parameter.al2023.value)
  instance_type          = var.instance_type
  subnet_id              = aws_subnet.public.id
  vpc_security_group_ids = [aws_security_group.web.id]
  iam_instance_profile   = aws_iam_instance_profile.web.name

  # A temporary public address so the first boot can download packages.
  # The Elastic IP below replaces it.
  associate_public_ip_address = true

  # IMDSv2 only: protects the instance metadata service from request-forgery attacks.
  metadata_options {
    http_tokens   = "required"
    http_endpoint = "enabled"
  }

  root_block_device {
    volume_size = 20
    volume_type = "gp3"
    encrypted   = true
  }

  # replace(...) turns Windows line endings into Linux ones, so the script runs on the server.
  user_data = replace(
    templatefile("${path.module}/user_data.sh", {
      compose_b64 = filebase64("${path.module}/../../../deploy/docker-compose.yml")
      caddy_b64   = filebase64("${path.module}/../../../deploy/Caddyfile")
      deploy_b64  = filebase64("${path.module}/../../../deploy/deploy.sh")
    }),
    "\r\n", "\n"
  )
  user_data_replace_on_change = true

  tags = { Name = "${local.name}-web" }

  lifecycle {
    # A newer image should not silently replace a server that is running.
    ignore_changes = [ami]
  }
}

# A fixed public address for the server.
resource "aws_eip" "web" {
  instance = aws_instance.web.id
  domain   = "vpc"

  tags = { Name = "${local.name}-web-eip" }

  depends_on = [aws_internet_gateway.main]
}