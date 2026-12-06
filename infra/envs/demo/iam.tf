data "aws_caller_identity" "current" {}

# "Who may wear this role?" Only EC2 instances.
data "aws_iam_policy_document" "ec2_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

# The identity of the web server: no passwords or keys on the machine, only this role.
resource "aws_iam_role" "web" {
  name               = "${local.name}-web-role"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume.json
}

locals {
  managed_policies = {
    ssm        = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"       # lets us manage the server without SSH
    ecr_read   = "arn:aws:iam::aws:policy/AmazonEC2ContainerRegistryReadOnly" # pull Docker images
    cloudwatch = "arn:aws:iam::aws:policy/CloudWatchAgentServerPolicy"        # send logs and metrics
  }
}

resource "aws_iam_role_policy_attachment" "web" {
  for_each = local.managed_policies

  role       = aws_iam_role.web.name
  policy_arn = each.value
}

# Least privilege: the server may read ONLY the secrets under /evexa/demo/.
data "aws_iam_policy_document" "read_secrets" {
  statement {
    sid       = "ReadProjectParameters"
    actions   = ["ssm:GetParameter", "ssm:GetParameters", "ssm:GetParametersByPath"]
    resources = ["arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.project}/${var.environment}/*"]
  }

  statement {
    sid       = "DecryptViaSsmOnly"
    actions   = ["kms:Decrypt"]
    resources = ["*"]

    condition {
      test     = "StringEquals"
      variable = "kms:ViaService"
      values   = ["ssm.${var.region}.amazonaws.com"]
    }
  }
}

resource "aws_iam_role_policy" "read_secrets" {
  name   = "read-project-secrets"
  role   = aws_iam_role.web.id
  policy = data.aws_iam_policy_document.read_secrets.json
}

# The wrapper that attaches the role to an EC2 instance.
resource "aws_iam_instance_profile" "web" {
  name = "${local.name}-web-profile"
  role = aws_iam_role.web.name
}