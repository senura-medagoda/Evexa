#!/bin/bash
# Source this file to get an "aws" command that runs the AWS CLI from a Docker image.
# The credentials are passed as environment variables, so they never appear on a command line.
aws() {
  docker run --rm \
    -e AWS_ACCESS_KEY_ID \
    -e AWS_SECRET_ACCESS_KEY \
    -e AWS_DEFAULT_REGION="${AWS_REGION}" \
    "${AWS_CLI_IMAGE}" "$@"
}