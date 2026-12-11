# The two ECR repositories were created in the bootstrap layer; look them up by name.
data "aws_ecr_repository" "backend" {
  name = "evexa-backend"
}

data "aws_ecr_repository" "frontend" {
  name = "evexa-frontend"
}

resource "aws_iam_user" "jenkins" {
  name = "${local.name}-jenkins-deployer"
}

data "aws_iam_policy_document" "jenkins" {
  statement {
    sid       = "EcrLogin"
    actions   = ["ecr:GetAuthorizationToken"]
    resources = ["*"]
  }

  statement {
    sid = "EcrPushToOurRepositoriesOnly"
    actions = [
      "ecr:BatchCheckLayerAvailability",
      "ecr:InitiateLayerUpload",
      "ecr:UploadLayerPart",
      "ecr:CompleteLayerUpload",
      "ecr:PutImage",
      "ecr:BatchGetImage",
      "ecr:DescribeImages",
    ]
    resources = [
      data.aws_ecr_repository.backend.arn,
      data.aws_ecr_repository.frontend.arn,
    ]
  }

  statement {
    sid     = "RunCommandOnTheWebServerOnly"
    actions = ["ssm:SendCommand"]
    resources = [
      aws_instance.web.arn,
      "arn:aws:ssm:${var.region}::document/AWS-RunShellScript",
    ]
  }

  statement {
    sid       = "ReadResults"
    actions   = ["ssm:GetCommandInvocation", "ec2:DescribeInstances"]
    resources = ["*"]
  }
}

resource "aws_iam_user_policy" "jenkins" {
  name   = "deploy"
  user   = aws_iam_user.jenkins.name
  policy = data.aws_iam_policy_document.jenkins.json
}

output "jenkins_user_name" {
  value = aws_iam_user.jenkins.name
}